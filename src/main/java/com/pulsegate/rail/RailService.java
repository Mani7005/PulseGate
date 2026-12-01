package com.pulsegate.rail;

import com.pulsegate.common.NotFoundException;
import com.pulsegate.rail.view.*;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Read side of the railway: stations, journey dates, search results, quota details. */
@Service
@Transactional(readOnly = true)
public class RailService {

    private final StationRepository stations;
    private final TrainRunRepository runs;
    private final QuotaRepository quotas;

    public RailService(StationRepository stations, TrainRunRepository runs, QuotaRepository quotas) {
        this.stations = stations;
        this.runs = runs;
        this.quotas = quotas;
    }

    public List<StationOption> stations() {
        return stations.findAll().stream()
                .sorted(Comparator.comparing(Station::getName))
                .map(s -> new StationOption(s.getCode(), s.getName()))
                .toList();
    }

    public List<DateOption> journeyDates() {
        LocalDate tomorrow = RailClock.today().plusDays(1);
        return runs.findJourneyDatesFrom(tomorrow).stream()
                .map(d -> new DateOption(d.toString(),
                        RailClock.day(d) + (d.equals(tomorrow) ? " (tomorrow)" : "")))
                .toList();
    }

    public List<TrainResult> search(String from, String to, LocalDate date) {
        Instant now = Instant.now();
        List<TrainRun> matching = runs.findByJourneyDate(date).stream()
                .filter(r -> blank(from) || r.getTrain().getFrom().getCode().equals(from))
                .filter(r -> blank(to) || r.getTrain().getTo().getCode().equals(to))
                .sorted(Comparator.comparing(r -> r.getTrain().getDeparts()))
                .toList();
        if (matching.isEmpty()) {
            return List.of();
        }

        Map<Long, List<Quota>> quotasByRun = quotas.findByRunIdIn(matching.stream().map(TrainRun::getId).toList())
                .stream()
                .collect(Collectors.groupingBy(q -> q.getRun().getId()));

        return matching.stream().map(run -> {
            Train t = run.getTrain();
            List<ClassAvailability> classes = quotasByRun.getOrDefault(run.getId(), List.of()).stream()
                    .sorted(Comparator.comparing(q -> q.getTravelClass().ordinal()))
                    .map(q -> availability(q, now))
                    .toList();
            return new TrainResult(t.getNumber(), t.getName(),
                    t.getFrom().getCode(), t.getFrom().getName(), t.getTo().getCode(), t.getTo().getName(),
                    RailClock.time(t.getDeparts()), RailClock.time(t.getArrives()),
                    formatDuration(t.travelTime()), t.getDayOffset() > 0,
                    t.getDistanceKm(), t.runningDaysText(),
                    RailClock.day(run.getJourneyDate()), classes);
        }).toList();
    }

    public QuotaView quota(Long quotaId) {
        Quota q = quotas.findById(quotaId)
                .orElseThrow(() -> new NotFoundException("That train and class couldn't be found."));
        Instant now = Instant.now();
        TrainRun run = q.getRun();
        Train t = run.getTrain();
        return new QuotaView(q.getId(), t.getNumber(), t.getName(),
                t.getFrom().getCode(), t.getFrom().getName(), t.getTo().getCode(), t.getTo().getName(),
                RailClock.day(run.getJourneyDate()), RailClock.time(t.getDeparts()), RailClock.time(t.getArrives()),
                RailClock.day(run.arrivalDate()), formatDuration(t.travelTime()),
                q.getTravelClass().code(), q.getTravelClass().label(), q.getCoach(), q.getFare(),
                q.getAvailableSeats(), q.getTotalSeats(),
                q.getOpensAt().toEpochMilli(), opensText(q.getOpensAt()),
                q.isOpen(now), q.hasDeparted(now), q.getTravelClass().isAc());
    }

    private ClassAvailability availability(Quota q, Instant now) {
        TravelClass c = q.getTravelClass();
        String state;
        String note;
        if (q.hasDeparted(now)) {
            state = "DEPARTED";
            note = "Departed";
        } else if (!q.isOpen(now)) {
            state = "UPCOMING";
            note = "Tatkal opens " + opensText(q.getOpensAt());
        } else if (q.getAvailableSeats() <= 0) {
            state = "SOLD_OUT";
            note = "Sold out";
        } else {
            state = "OPEN";
            note = q.getAvailableSeats() + " available";
        }
        return new ClassAvailability(q.getId(), c.code(), c.label(), q.getFare(),
                q.getAvailableSeats(), q.getTotalSeats(), state, note);
    }

    static String opensText(Instant opensAt) {
        LocalDate day = opensAt.atZone(RailClock.IST).toLocalDate();
        String when = day.equals(RailClock.today()) ? "today" : RailClock.shortDay(opensAt);
        return RailClock.time(opensAt) + " " + when;
    }

    static String formatDuration(Duration d) {
        return d.toHours() + "h " + String.format("%02d", d.toMinutesPart()) + "m";
    }

    private static boolean blank(String s) {
        return s == null || s.isBlank();
    }
}
