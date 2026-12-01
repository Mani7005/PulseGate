package com.pulsegate.rail;

import jakarta.persistence.*;

/** One physical berth or seat. ticketId is null while it's free. */
@Entity
@Table(name = "seats")
public class Seat {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "quota_id", nullable = false)
    private Long quotaId;

    @Column(nullable = false)
    private String coach;

    @Column(name = "berth_no", nullable = false)
    private int berthNo;

    @Enumerated(EnumType.STRING)
    @Column(name = "berth_type", nullable = false)
    private BerthType berthType;

    @Column(name = "ticket_id")
    private Long ticketId;

    protected Seat() {
    }

    public Seat(Long quotaId, String coach, int berthNo, BerthType berthType) {
        this.quotaId = quotaId;
        this.coach = coach;
        this.berthNo = berthNo;
        this.berthType = berthType;
    }

    public void assignTo(Long ticketId) {
        this.ticketId = ticketId;
    }

    public Long getId() { return id; }
    public Long getQuotaId() { return quotaId; }
    public String getCoach() { return coach; }
    public int getBerthNo() { return berthNo; }
    public BerthType getBerthType() { return berthType; }
    public Long getTicketId() { return ticketId; }
}
