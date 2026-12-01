package com.pulsegate.ticket;

import com.pulsegate.rail.BerthPreference;
import com.pulsegate.rail.BerthType;
import com.pulsegate.rail.Quota;
import com.pulsegate.rail.QuotaRepository;
import com.pulsegate.rail.RailClock;
import com.pulsegate.rail.Seat;
import com.pulsegate.rail.SeatRepository;
import com.pulsegate.rail.Train;
import com.pulsegate.rail.TrainRun;
import com.pulsegate.ticket.dto.PassengerInput;
import com.pulsegate.ticket.dto.PassengerView;
import com.pulsegate.ticket.dto.TicketView;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Books Tatkal tickets safely under heavy concurrency, in three layers:
 *
 *  1. Redis (atomic Lua): rejects sold-out and duplicate requests in microseconds, before the database.
 *  2. Database counter: one atomic UPDATE takes n berths only if n are free (never negative).
 *  3. Berth allocation: SELECT ... FOR UPDATE SKIP LOCKED gives each passenger a distinct berth
 *     without bookings waiting on each other.
 *
 * If anything after step 1 fails, the Redis reservation is given back (compensation).
 */
@Service
public class TatkalBookingService {

    public static final int MAX_PASSENGERS = 4; // Tatkal allows up to 4 passengers per ticket
    private static final int SENIOR_AGE = 60;

    private final QuotaRepository quotas;
    private final SeatRepository seats;
    private final TicketRepository tickets;
    private final PassengerRepository passengers;
    private final TatkalInventory inventory;
    private final TransactionTemplate tx;
    private final SecureRandom random = new SecureRandom();

    public TatkalBookingService(QuotaRepository quotas, SeatRepository seats, TicketRepository tickets,
                                PassengerRepository passengers, TatkalInventory inventory, TransactionTemplate tx) {
        this.quotas = quotas;
        this.seats = seats;
        this.tickets = tickets;
        this.passengers = passengers;
        this.inventory = inventory;
        this.tx = tx;
    }

    // ------------------------------------------------------------------ booking

    public TicketView book(Long quotaId, String username, List<PassengerInput> people) {
        validate(people);
        Quota quota = findQuota(quotaId);
        assertBookable(quota);
        int n = people.size();

        TatkalInventory.Result result = inventory.reserve(quotaId, username, n);
        if (result == TatkalInventory.Result.NOT_LOADED) {
            inventory.loadIfAbsent(quotaId, quota.getAvailableSeats());
            result = inventory.reserve(quotaId, username, n);
        }
        switch (result) {
            case SOLD_OUT -> throw TatkalException.soldOut();
            case NOT_ENOUGH -> throw TatkalException.notEnough(remainingOrZero(quotaId));
            case DUPLICATE -> throw TatkalException.alreadyBooked();
            case NOT_LOADED -> throw new IllegalStateException("Berth counter for quota " + quotaId + " is not loaded");
            case RESERVED -> { /* continue */ }
        }

        try {
            return tx.execute(status -> confirm(quota, username, people));
        } catch (RuntimeException e) {
            inventory.release(quotaId, username, n);
            throw e;
        }
    }

    private TicketView confirm(Quota quota, String username, List<PassengerInput> people) {
        int n = people.size();
        if (quotas.takeSeats(quota.getId(), n) == 0) {
            throw TatkalException.soldOut();
        }

        Ticket ticket = tickets.saveAndFlush(new Ticket(newPnr(), quota.getId(), username, quota.getFare() * n));

        List<Passenger> saved = new ArrayList<>();
        for (PassengerInput p : people) {
            Seat seat = seats.lockFreeSeat(quota.getId(), preferredTypes(p))
                    .orElseThrow(() -> new IllegalStateException("Berth counter and berth map disagree"));
            seat.assignTo(ticket.getId());
            seats.saveAndFlush(seat);
            saved.add(passengers.save(new Passenger(ticket.getId(), p.name().trim(), p.age(), p.gender(),
                    seat.getCoach(), seat.getBerthNo(), seat.getBerthType())));
        }
        return toView(ticket, quota, saved);
    }

    // ------------------------------------------------------------------ cancellation

    public TicketView cancel(String pnr, String username, boolean admin) {
        record Cancelled(TicketView view, Long quotaId, String owner, int berths) {}

        Cancelled c = tx.execute(status -> {
            Ticket ticket = ownedTicket(tickets.lockByPnr(pnr), pnr, username, admin);
            if (ticket.getStatus() != TicketStatus.CONFIRMED) {
                throw TatkalException.alreadyCancelled();
            }
            Quota quota = findQuota(ticket.getQuotaId());
            if (quota.hasDeparted(Instant.now())) {
                throw TatkalException.departed();
            }
            ticket.cancel();
            int freed = seats.releaseByTicket(ticket.getId());
            quotas.returnSeats(quota.getId(), freed);
            List<Passenger> list = passengers.findByTicketIdOrderByIdAsc(ticket.getId());
            return new Cancelled(toView(ticket, quota, list), quota.getId(), ticket.getUsername(), freed);
        });

        inventory.release(c.quotaId(), c.owner(), c.berths());
        return c.view();
    }

    /** Admin: wipe all bookings of a quota so a demo can be run again. */
    public void resetQuota(Long quotaId) {
        tx.executeWithoutResult(status -> {
            Quota quota = findQuota(quotaId);
            List<Long> ticketIds = tickets.findByQuotaId(quotaId).stream().map(Ticket::getId).toList();
            seats.releaseAll(quotaId);
            if (!ticketIds.isEmpty()) {
                passengers.deleteByTicketIds(ticketIds);
                tickets.deleteAllById(ticketIds);
            }
            quota.resetSeats();
        });
        inventory.clear(quotaId);
    }

    // ------------------------------------------------------------------ reading

    public TicketView ticket(String pnr, String username, boolean admin) {
        return tx.execute(status -> {
            Ticket ticket = ownedTicket(tickets.findByPnr(pnr), pnr, username, admin);
            return toView(ticket, findQuota(ticket.getQuotaId()),
                    passengers.findByTicketIdOrderByIdAsc(ticket.getId()));
        });
    }

    public List<TicketView> ticketsOf(String username) {
        return tx.execute(status -> {
            List<Ticket> list = tickets.findByUsernameOrderByBookedAtDesc(username);
            Map<Long, List<Passenger>> byTicket = passengers
                    .findByTicketIdIn(list.stream().map(Ticket::getId).toList()).stream()
                    .sorted(Comparator.comparing(Passenger::getId))
                    .collect(Collectors.groupingBy(Passenger::getTicketId));
            return list.stream()
                    .map(t -> toView(t, findQuota(t.getQuotaId()), byTicket.getOrDefault(t.getId(), List.of())))
                    .toList();
        });
    }

    // ------------------------------------------------------------------ helpers

    private void validate(List<PassengerInput> people) {
        if (people == null || people.isEmpty()) {
            throw TatkalException.invalidPassengers("Add at least one passenger.");
        }
        if (people.size() > MAX_PASSENGERS) {
            throw TatkalException.invalidPassengers("A Tatkal ticket can have at most " + MAX_PASSENGERS + " passengers.");
        }
        for (PassengerInput p : people) {
            if (p == null || p.name() == null || p.name().trim().length() < 2) {
                throw TatkalException.invalidPassengers("Each passenger needs a name of at least 2 letters.");
            }
            if (p.age() < 1 || p.age() > 125) {
                throw TatkalException.invalidPassengers("Enter an age between 1 and 125 for " + p.name().trim() + ".");
            }
            if (p.gender() == null) {
                throw TatkalException.invalidPassengers("Choose a gender for " + p.name().trim() + ".");
            }
        }
    }

    private void assertBookable(Quota quota) {
        Instant now = Instant.now();
        if (quota.hasDeparted(now)) {
            throw TatkalException.departed();
        }
        if (!quota.isOpen(now)) {
            throw TatkalException.notOpen(RailClock.time(quota.getOpensAt()) + " on " + RailClock.shortDay(quota.getOpensAt()));
        }
    }

    /** Seniors with no preference are given lower berths first, like the real system tries to. */
    private static List<String> preferredTypes(PassengerInput p) {
        BerthPreference pref = p.preference() == null ? BerthPreference.NONE : p.preference();
        if (pref == BerthPreference.NONE && p.age() >= SENIOR_AGE) {
            pref = BerthPreference.LOWER;
        }
        List<String> types = pref.types().stream().map(BerthType::name).toList();
        return types.isEmpty() ? List.of("NONE") : types; // SQL IN () can't be empty
    }

    private Ticket ownedTicket(Optional<Ticket> result, String pnr, String username, boolean admin) {
        Ticket ticket = result.orElseThrow(() -> TatkalException.notFound("No ticket with PNR " + pnr + "."));
        if (!admin && !ticket.getUsername().equalsIgnoreCase(username)) {
            throw TatkalException.notFound("No ticket with PNR " + pnr + ".");
        }
        return ticket;
    }

    private Quota findQuota(Long quotaId) {
        return quotas.findById(quotaId).orElseThrow(() -> TatkalException.notFound("That train and class couldn't be found."));
    }

    private long remainingOrZero(Long quotaId) {
        Long left = inventory.remaining(quotaId);
        return left == null ? 0 : Math.max(0, left);
    }

    private String newPnr() {
        return (1 + random.nextInt(9)) + String.format("%09d", random.nextInt(1_000_000_000));
    }

    private static TicketView toView(Ticket ticket, Quota quota, List<Passenger> list) {
        TrainRun run = quota.getRun();
        Train t = run.getTrain();
        List<PassengerView> people = new ArrayList<>();
        for (int i = 0; i < list.size(); i++) {
            Passenger p = list.get(i);
            people.add(new PassengerView(i + 1, p.getName(), p.getAge(), p.getGender().label(),
                    p.getCoach(), p.getBerthNo(), p.getBerthType() == null ? null : p.getBerthType().label()));
        }
        boolean cancellable = ticket.getStatus() == TicketStatus.CONFIRMED && !quota.hasDeparted(Instant.now());
        return new TicketView(ticket.getPnr(), ticket.getStatus().name(), cancellable,
                t.getNumber(), t.getName(),
                t.getFrom().getCode(), t.getFrom().getName(), t.getTo().getCode(), t.getTo().getName(),
                RailClock.day(run.getJourneyDate()), RailClock.time(t.getDeparts()), RailClock.time(t.getArrives()),
                RailClock.day(run.arrivalDate()),
                quota.getTravelClass().code(), quota.getTravelClass().label(), quota.getCoach(),
                ticket.getTotalFare(), RailClock.stamp(ticket.getBookedAt()),
                ticket.getCancelledAt() == null ? null : RailClock.stamp(ticket.getCancelledAt()),
                ticket.getUsername(), people);
    }
}
