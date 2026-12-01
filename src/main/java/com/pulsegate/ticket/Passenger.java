package com.pulsegate.ticket;

import com.pulsegate.rail.BerthType;
import jakarta.persistence.*;

@Entity
@Table(name = "passengers")
public class Passenger {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "ticket_id", nullable = false)
    private Long ticketId;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false)
    private int age;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Gender gender;

    private String coach;

    @Column(name = "berth_no")
    private Integer berthNo;

    @Enumerated(EnumType.STRING)
    @Column(name = "berth_type")
    private BerthType berthType;

    protected Passenger() {
    }

    public Passenger(Long ticketId, String name, int age, Gender gender, String coach, int berthNo, BerthType berthType) {
        this.ticketId = ticketId;
        this.name = name;
        this.age = age;
        this.gender = gender;
        this.coach = coach;
        this.berthNo = berthNo;
        this.berthType = berthType;
    }

    public Long getId() { return id; }
    public Long getTicketId() { return ticketId; }
    public String getName() { return name; }
    public int getAge() { return age; }
    public Gender getGender() { return gender; }
    public String getCoach() { return coach; }
    public Integer getBerthNo() { return berthNo; }
    public BerthType getBerthType() { return berthType; }
}
