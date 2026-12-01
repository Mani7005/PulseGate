package com.pulsegate.booking;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "bookings")
public class Booking {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "event_id", nullable = false)
    private Long eventId;

    @Column(name = "user_id", nullable = false)
    private String userId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private BookingStatus status;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected Booking() {
        // required by JPA
    }

    public Booking(Long eventId, String userId) {
        this.eventId = eventId;
        this.userId = userId;
        this.status = BookingStatus.CONFIRMED;
        this.createdAt = Instant.now();
    }

    public Long getId() { return id; }
    public Long getEventId() { return eventId; }
    public String getUserId() { return userId; }
    public BookingStatus getStatus() { return status; }
    public Instant getCreatedAt() { return createdAt; }
}
