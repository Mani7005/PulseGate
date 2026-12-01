package com.pulsegate.rail;

import jakarta.persistence.*;

/** Tatkal fare per passenger for one class of one train. Set by the admin. */
@Entity
@Table(name = "train_fares")
public class TrainFare {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "train_id", nullable = false)
    private Long trainId;

    @Enumerated(EnumType.STRING)
    @Column(name = "travel_class", nullable = false)
    private TravelClass travelClass;

    @Column(nullable = false)
    private int fare;

    protected TrainFare() {
    }

    public TrainFare(Long trainId, TravelClass travelClass, int fare) {
        this.trainId = trainId;
        this.travelClass = travelClass;
        this.fare = fare;
    }

    public void changeFare(int fare) {
        this.fare = fare;
    }

    public Long getId() { return id; }
    public Long getTrainId() { return trainId; }
    public TravelClass getTravelClass() { return travelClass; }
    public int getFare() { return fare; }
}
