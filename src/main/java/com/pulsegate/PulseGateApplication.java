package com.pulsegate;

import java.util.TimeZone;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class PulseGateApplication {
    public static void main(String[] args) {
        // Run the app in UTC so the DB driver never sends a local timezone name
        // (Windows reports "Asia/Calcutta", which Postgres rejects).
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
        SpringApplication.run(PulseGateApplication.class, args);
    }
}
