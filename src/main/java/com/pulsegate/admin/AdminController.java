package com.pulsegate.admin;

import com.pulsegate.queue.QueueService;
import com.pulsegate.rail.Quota;
import com.pulsegate.rail.QuotaRepository;
import com.pulsegate.rail.RailClock;
import com.pulsegate.rail.Train;
import com.pulsegate.rail.TrainFare;
import com.pulsegate.rail.TrainFareRepository;
import com.pulsegate.rail.TrainRepository;
import com.pulsegate.rail.TravelClass;
import com.pulsegate.ticket.TatkalBookingService;
import com.pulsegate.ticket.TatkalException;
import com.pulsegate.ticket.TatkalInventory;
import com.pulsegate.ticket.TicketRepository;
import com.pulsegate.ticket.TicketStatus;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

/** Admin control room API (ADMIN role only, see SecurityConfig). */
@RestController
@RequestMapping("/api/admin")
public class AdminController {

    public record QuotaRow(Long quotaId, String trainNumber, String trainName, String route, String journeyDate,
                           String classCode, String coach, String opensAt, boolean open,
                           int total, int available, Long redisSeats, long waiting, long admitted, long tickets) {}

    public record FareRow(Long fareId, String trainNumber, String trainName, String classCode, String classLabel, int fare) {}

    public record FareUpdate(Long fareId, int fare) {}

    public record Overview(int admitRatePerSecond, List<String> dates, String date, List<QuotaRow> rows) {}

    private final QuotaRepository quotas;
    private final TicketRepository tickets;
    private final TatkalInventory inventory;
    private final TatkalBookingService booking;
    private final QueueService queue;
    private final TrainFareRepository fares;
    private final TrainRepository trains;

    public AdminController(QuotaRepository quotas, TicketRepository tickets, TatkalInventory inventory,
                           TatkalBookingService booking, QueueService queue,
                           TrainFareRepository fares, TrainRepository trains) {
        this.fares = fares;
        this.trains = trains;
        this.quotas = quotas;
        this.tickets = tickets;
        this.inventory = inventory;
        this.booking = booking;
        this.queue = queue;
    }

    @GetMapping("/overview")
    @Transactional(readOnly = true)
    public Overview overview(@RequestParam(required = false) String date) {
        LocalDate tomorrow = RailClock.today().plusDays(1);
        List<String> dates = List.of(tomorrow.toString(), tomorrow.plusDays(1).toString());
        LocalDate day = date == null || date.isBlank() ? tomorrow : LocalDate.parse(date);
        Instant now = Instant.now();

        List<QuotaRow> rows = quotas.findByRunJourneyDate(day).stream()
                .sorted(Comparator.comparing((Quota q) -> q.getRun().getTrain().getDeparts())
                        .thenComparing(q -> q.getTravelClass().ordinal()))
                .map(q -> {
                    Train t = q.getRun().getTrain();
                    return new QuotaRow(q.getId(), t.getNumber(), t.getName(),
                            t.getFrom().getCode() + " to " + t.getTo().getCode(),
                            RailClock.shortDay(q.getRun().getJourneyDate()),
                            q.getTravelClass().code(), q.getCoach(),
                            RailClock.time(q.getOpensAt()) + ", " + RailClock.shortDay(q.getOpensAt()),
                            q.isOpen(now), q.getTotalSeats(), q.getAvailableSeats(),
                            inventory.remaining(q.getId()), queue.waitingCount(q.getId()),
                            queue.admittedCount(q.getId()),
                            tickets.countByQuotaIdAndStatus(q.getId(), TicketStatus.CONFIRMED));
                })
                .toList();
        return new Overview(queue.getAdmitRatePerSecond(), dates, day.toString(), rows);
    }

    /** Open Tatkal for this quota in N seconds (0 = right now). Handy for demos. */
    @PostMapping("/quotas/{quotaId}/open")
    @Transactional
    public Map<String, String> open(@PathVariable Long quotaId, @RequestParam(defaultValue = "0") int inSeconds) {
        Quota quota = quotas.findById(quotaId)
                .orElseThrow(() -> TatkalException.notFound("That train and class couldn't be found."));
        Instant when = Instant.now().plusSeconds(Math.max(0, inSeconds));
        quota.scheduleOpening(when);
        return Map.of("message", inSeconds <= 0
                ? "Tatkal is now open for " + quota.getTravelClass().code() + "."
                : "Tatkal opens at " + RailClock.time(when) + " (in " + inSeconds + " seconds).");
    }

    @PostMapping("/quotas/{quotaId}/rush")
    public Map<String, String> rush(@PathVariable Long quotaId, @RequestParam(defaultValue = "300") int users) {
        return Map.of("message", queue.simulateRush(quotaId, Math.max(1, Math.min(users, 20_000))));
    }

    @PostMapping("/quotas/{quotaId}/reset")
    public Map<String, String> reset(@PathVariable Long quotaId) {
        queue.clear(quotaId);
        booking.resetQuota(quotaId);
        return Map.of("message", "All bookings and the queue were cleared. Every berth is free again.");
    }

    @GetMapping("/fares")
    @Transactional(readOnly = true)
    public List<FareRow> fares() {
        Map<Long, Train> byId = trains.findAll().stream()
                .collect(java.util.stream.Collectors.toMap(Train::getId, t -> t));
        return fares.findAll().stream()
                .filter(f -> byId.containsKey(f.getTrainId()))
                .sorted(Comparator.comparing((TrainFare f) -> byId.get(f.getTrainId()).getNumber())
                        .thenComparing(f -> f.getTravelClass().ordinal()))
                .map(f -> {
                    Train t = byId.get(f.getTrainId());
                    TravelClass c = f.getTravelClass();
                    return new FareRow(f.getId(), t.getNumber(), t.getName(), c.code(), c.label(), f.getFare());
                })
                .toList();
    }

    /** Sets the Tatkal fare for a train and class; applies to every upcoming run. Booked tickets keep their fare. */
    @PutMapping("/fares")
    @Transactional
    public Map<String, String> updateFare(@RequestBody FareUpdate req) {
        if (req.fare() < 1 || req.fare() > 100_000) {
            throw TatkalException.invalidPassengers("Enter a fare between ₹1 and ₹1,00,000.");
        }
        TrainFare fare = fares.findById(req.fareId())
                .orElseThrow(() -> TatkalException.notFound("That fare couldn't be found."));
        fare.changeFare(req.fare());
        quotas.updateFare(fare.getTrainId(), fare.getTravelClass(), req.fare(), RailClock.today());
        Train t = trains.findById(fare.getTrainId()).orElseThrow();
        return Map.of("message", t.getNumber() + " " + fare.getTravelClass().code()
                + " Tatkal fare is now ₹" + String.format("%,d", req.fare()) + ".");
    }

    @PutMapping("/admission-rate")
    public Map<String, Integer> setRate(@RequestParam int perSecond) {
        queue.setAdmitRatePerSecond(perSecond);
        return Map.of("admitRatePerSecond", queue.getAdmitRatePerSecond());
    }
}
