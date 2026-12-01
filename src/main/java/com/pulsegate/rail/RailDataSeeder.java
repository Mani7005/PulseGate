package com.pulsegate.rail;

import com.pulsegate.user.Role;
import com.pulsegate.user.UserService;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Loads the timetable and keeps train runs (with Tatkal quotas and berths) available for
 * tomorrow and the day after, only on the days each train actually runs.
 *
 * Timings, distances and running days are from Indian Railways public schedules (checked Nov 2026).
 * Tatkal fares start from the defaults below and are meant to be set by the admin (Admin, Tatkal fares).
 * Only classes that have a Tatkal quota are listed (no Tatkal in First AC).
 */
@Component
public class RailDataSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(RailDataSeeder.class);

    /** Starting fares only. Change them in the admin page; they apply to every upcoming run. */
    private static final Map<TravelClass, Integer> DEFAULT_FARES = Map.of(
            TravelClass.SL, 545, TravelClass.THREE_A, 1470, TravelClass.TWO_A, 2110,
            TravelClass.CC, 1045, TravelClass.EC, 2080);

    private record TrainSpec(String number, String name, String from, String to, String departs, String arrives,
                             int dayOffset, int distanceKm, String runningDays, List<TravelClass> classes) {}

    //                                                                                   arrive day, km,  Mon..Sun
    private static final List<TrainSpec> TIMETABLE = List.of(
            new TrainSpec("12029", "Swarna Shatabdi", "NDLS", "ASR", "07:20", "13:30", 0, 448, "1110111", List.of(TravelClass.CC, TravelClass.EC)),
            new TrainSpec("12013", "Amritsar Shatabdi", "NDLS", "ASR", "16:30", "23:05", 0, 448, "1111111", List.of(TravelClass.CC, TravelClass.EC)),
            new TrainSpec("12045", "Chandigarh Shatabdi", "NDLS", "CDG", "19:15", "22:35", 0, 244, "1101111", List.of(TravelClass.CC, TravelClass.EC)),
            new TrainSpec("12425", "Jammu Rajdhani", "NDLS", "JAT", "20:40", "05:00", 1, 577, "1111111", List.of(TravelClass.THREE_A, TravelClass.TWO_A)),
            new TrainSpec("12951", "Mumbai Tejas Rajdhani", "MMCT", "NDLS", "17:00", "08:32", 1, 1384, "1111111", List.of(TravelClass.THREE_A, TravelClass.TWO_A)),
            new TrainSpec("12903", "Golden Temple Mail", "BDTS", "ASR", "18:45", "23:45", 1, 1882, "1111111", List.of(TravelClass.SL, TravelClass.THREE_A, TravelClass.TWO_A)));

    private final StationRepository stations;
    private final TrainRepository trains;
    private final TrainRunRepository runs;
    private final QuotaRepository quotas;
    private final SeatRepository seats;
    private final TrainFareRepository fares;
    private final UserService users;
    private final TransactionTemplate tx;

    public RailDataSeeder(StationRepository stations, TrainRepository trains, TrainRunRepository runs,
                          QuotaRepository quotas, SeatRepository seats, TrainFareRepository fares,
                          UserService users, TransactionTemplate tx) {
        this.stations = stations;
        this.trains = trains;
        this.runs = runs;
        this.quotas = quotas;
        this.seats = seats;
        this.fares = fares;
        this.users = users;
        this.tx = tx;
    }

    @Override
    public void run(ApplicationArguments args) {
        users.createIfMissing("admin@pulsegate.in", "Station Admin", "Admin@123", Role.ADMIN);
        users.createIfMissing("demo@pulsegate.in", "Demo Passenger", "Demo@123", Role.USER);
        tx.executeWithoutResult(status -> {
            seedTimetable();
            ensureUpcomingRuns();
        });
    }

    @Scheduled(cron = "0 5 0 * * *", zone = "Asia/Kolkata")
    public void nightly() {
        tx.executeWithoutResult(status -> ensureUpcomingRuns());
    }

    private void seedTimetable() {
        if (trains.count() > 0) {
            return;
        }
        stations.saveAll(List.of(
                new Station("NDLS", "New Delhi"), new Station("ASR", "Amritsar Jn"),
                new Station("CDG", "Chandigarh"), new Station("JAT", "Jammu Tawi"),
                new Station("MMCT", "Mumbai Central"), new Station("BDTS", "Bandra Terminus")));
        for (TrainSpec t : TIMETABLE) {
            Train train = trains.save(new Train(t.number(), t.name(),
                    stations.getReferenceById(t.from()), stations.getReferenceById(t.to()),
                    LocalTime.parse(t.departs()), LocalTime.parse(t.arrives()),
                    t.dayOffset(), t.distanceKm(), t.runningDays()));
            for (TravelClass c : t.classes()) {
                fares.save(new TrainFare(train.getId(), c, DEFAULT_FARES.get(c)));
            }
        }
        log.info("Loaded timetable: {} trains", TIMETABLE.size());
    }

    /** Tatkal books one day ahead, so runs exist for tomorrow and the day after (when the train runs). */
    private void ensureUpcomingRuns() {
        LocalDate tomorrow = RailClock.today().plusDays(1);
        for (Train train : trains.findAll()) {
            for (LocalDate date : List.of(tomorrow, tomorrow.plusDays(1))) {
                if (train.runsOn(date) && !runs.existsByTrainIdAndJourneyDate(train.getId(), date)) {
                    createRun(train, date);
                }
            }
        }
    }

    private void createRun(Train train, LocalDate date) {
        TrainRun run = runs.save(new TrainRun(train, date));
        for (TravelClass travelClass : classesFor(train.getNumber())) {
            int fare = fares.findByTrainIdAndTravelClass(train.getId(), travelClass)
                    .map(TrainFare::getFare)
                    .orElse(DEFAULT_FARES.get(travelClass));
            Instant opensAt = RailClock.at(date.minusDays(1), LocalTime.of(travelClass.opensAtHour(), 0));
            Quota quota = quotas.save(new Quota(run, travelClass, fare, opensAt));
            List<Seat> berths = new ArrayList<>(quota.getTotalSeats());
            for (int n = 1; n <= quota.getTotalSeats(); n++) {
                berths.add(new Seat(quota.getId(), quota.getCoach(), n, travelClass.berthType(n)));
            }
            seats.saveAll(berths);
        }
        log.info("Created run {} {} on {}", train.getNumber(), train.getName(), date);
    }

    private static List<TravelClass> classesFor(String trainNumber) {
        return TIMETABLE.stream()
                .filter(t -> t.number().equals(trainNumber))
                .findFirst()
                .map(TrainSpec::classes)
                .orElse(List.of());
    }
}
