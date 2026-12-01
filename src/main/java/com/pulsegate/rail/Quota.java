package com.pulsegate.rail;

import jakarta.persistence.*;
import java.time.Instant;

/** The Tatkal quota of one class on one train run. This is the thing people queue for. */
@Entity
@Table(name = "quotas")
public class Quota {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "run_id")
    private TrainRun run;

    @Enumerated(EnumType.STRING)
    @Column(name = "travel_class", nullable = false)
    private TravelClass travelClass;

    @Column(nullable = false)
    private String coach;

    @Column(nullable = false)
    private int fare;

    @Column(name = "total_seats", nullable = false)
    private int totalSeats;

    @Column(name = "available_seats", nullable = false)
    private int availableSeats;

    @Column(name = "opens_at", nullable = false)
    private Instant opensAt;

    @Version
    private Long version;

    protected Quota() {
    }

    public Quota(TrainRun run, TravelClass travelClass, int fare, Instant opensAt) {
        this.run = run;
        this.travelClass = travelClass;
        this.coach = travelClass.tatkalCoach();
        this.fare = fare;
        this.totalSeats = travelClass.tatkalSeats();
        this.availableSeats = totalSeats;
        this.opensAt = opensAt;
    }

    public boolean isOpen(Instant now) {
        return !now.isBefore(opensAt);
    }

    public boolean hasDeparted(Instant now) {
        return !now.isBefore(run.departureTime());
    }

    public void scheduleOpening(Instant when) {
        this.opensAt = when;
    }

    public void resetSeats() {
        this.availableSeats = totalSeats;
    }

    public Long getId() { return id; }
    public TrainRun getRun() { return run; }
    public TravelClass getTravelClass() { return travelClass; }
    public String getCoach() { return coach; }
    public int getFare() { return fare; }
    public int getTotalSeats() { return totalSeats; }
    public int getAvailableSeats() { return availableSeats; }
    public Instant getOpensAt() { return opensAt; }
}
