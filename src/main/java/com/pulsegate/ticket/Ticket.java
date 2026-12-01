package com.pulsegate.ticket;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "tickets")
public class Ticket {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String pnr;

    @Column(name = "quota_id", nullable = false)
    private Long quotaId;

    @Column(nullable = false)
    private String username;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TicketStatus status;

    @Column(name = "total_fare", nullable = false)
    private int totalFare;

    @Column(name = "booked_at", nullable = false)
    private Instant bookedAt;

    @Column(name = "cancelled_at")
    private Instant cancelledAt;

    protected Ticket() {
    }

    public Ticket(String pnr, Long quotaId, String username, int totalFare) {
        this.pnr = pnr;
        this.quotaId = quotaId;
        this.username = username;
        this.totalFare = totalFare;
        this.status = TicketStatus.CONFIRMED;
        this.bookedAt = Instant.now();
    }

    public void cancel() {
        this.status = TicketStatus.CANCELLED;
        this.cancelledAt = Instant.now();
    }

    public Long getId() { return id; }
    public String getPnr() { return pnr; }
    public Long getQuotaId() { return quotaId; }
    public String getUsername() { return username; }
    public TicketStatus getStatus() { return status; }
    public int getTotalFare() { return totalFare; }
    public Instant getBookedAt() { return bookedAt; }
    public Instant getCancelledAt() { return cancelledAt; }
}
