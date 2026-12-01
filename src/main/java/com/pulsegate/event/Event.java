package com.pulsegate.event;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "events")
public class Event {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String name;

    @Column(name = "total_seats", nullable = false)
    private int totalSeats;

    @Column(name = "available_seats", nullable = false)
    private int availableSeats;

    @Column(name = "start_time", nullable = false)
    private Instant startTime;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Version
    private Long version;

    protected Event() {
        // required by JPA
    }

    public Event(String name, int totalSeats, Instant startTime) {
        this.name = name;
        this.totalSeats = totalSeats;
        this.availableSeats = totalSeats;
        this.startTime = startTime;
        this.createdAt = Instant.now();
    }

    public void decrementSeats() {
        this.availableSeats--;
    }

    public Long getId() { return id; }
    public String getName() { return name; }
    public int getTotalSeats() { return totalSeats; }
    public int getAvailableSeats() { return availableSeats; }
    public Instant getStartTime() { return startTime; }
    public Instant getCreatedAt() { return createdAt; }
    public Long getVersion() { return version; }
}
