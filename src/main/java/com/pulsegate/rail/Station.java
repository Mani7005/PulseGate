package com.pulsegate.rail;

import jakarta.persistence.*;

@Entity
@Table(name = "stations")
public class Station {

    @Id
    private String code;

    @Column(nullable = false)
    private String name;

    protected Station() {
    }

    public Station(String code, String name) {
        this.code = code;
        this.name = name;
    }

    public String getCode() { return code; }
    public String getName() { return name; }
}
