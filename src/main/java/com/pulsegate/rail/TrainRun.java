package com.pulsegate.rail;

import jakarta.persistence.*;
import java.time.Instant;
import java.time.LocalDate;

/** A train running on one specific date. */
@Entity
@Table(name = "train_runs")
public class TrainRun {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "train_id")
    private Train train;

    @Column(name = "journey_date", nullable = false)
    private LocalDate journeyDate;

    protected TrainRun() {
    }

    public TrainRun(Train train, LocalDate journeyDate) {
        this.train = train;
        this.journeyDate = journeyDate;
    }

    public Instant departureTime() {
        return RailClock.at(journeyDate, train.getDeparts());
    }

    public LocalDate arrivalDate() {
        return journeyDate.plusDays(train.getDayOffset());
    }

    public Long getId() { return id; }
    public Train getTrain() { return train; }
    public LocalDate getJourneyDate() { return journeyDate; }
}
