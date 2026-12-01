package com.pulsegate.rail;

import jakarta.persistence.*;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDate;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.time.LocalTime;

@Entity
@Table(name = "trains")
public class Train {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String number;

    @Column(nullable = false)
    private String name;

    @ManyToOne(optional = false)
    @JoinColumn(name = "from_station")
    private Station from;

    @ManyToOne(optional = false)
    @JoinColumn(name = "to_station")
    private Station to;

    @Column(nullable = false)
    private LocalTime departs;

    @Column(nullable = false)
    private LocalTime arrives;

    @Column(name = "day_offset", nullable = false)
    private int dayOffset;

    @Column(name = "distance_km", nullable = false)
    private int distanceKm;

    /** Seven characters for Monday..Sunday; '1' means the train runs that day. */
    @Column(name = "running_days", nullable = false)
    private String runningDays;

    protected Train() {
    }

    public Train(String number, String name, Station from, Station to, LocalTime departs, LocalTime arrives,
                 int dayOffset, int distanceKm, String runningDays) {
        this.distanceKm = distanceKm;
        this.runningDays = runningDays;
        this.number = number;
        this.name = name;
        this.from = from;
        this.to = to;
        this.departs = departs;
        this.arrives = arrives;
        this.dayOffset = dayOffset;
    }

    public boolean runsOn(LocalDate date) {
        return runningDays.charAt(date.getDayOfWeek().getValue() - 1) == '1';
    }

    /** "Daily", or e.g. "Not on Thu". */
    public String runningDaysText() {
        List<String> off = new ArrayList<>();
        for (DayOfWeek d : DayOfWeek.values()) {
            if (runningDays.charAt(d.getValue() - 1) != '1') {
                off.add(d.getDisplayName(TextStyle.SHORT, Locale.ENGLISH));
            }
        }
        return off.isEmpty() ? "Daily" : "Not on " + String.join(", ", off);
    }

    public Duration travelTime() {
        return Duration.between(departs, arrives).plusDays(dayOffset);
    }

    public Long getId() { return id; }
    public String getNumber() { return number; }
    public String getName() { return name; }
    public Station getFrom() { return from; }
    public Station getTo() { return to; }
    public LocalTime getDeparts() { return departs; }
    public LocalTime getArrives() { return arrives; }
    public int getDayOffset() { return dayOffset; }
    public int getDistanceKm() { return distanceKm; }
    public String getRunningDays() { return runningDays; }
}
