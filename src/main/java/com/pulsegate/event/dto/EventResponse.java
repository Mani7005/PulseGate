package com.pulsegate.event.dto;

import com.pulsegate.event.Event;
import java.time.Instant;

public record EventResponse(Long id, String name, int totalSeats, int availableSeats, Instant startTime) {
    public static EventResponse from(Event e) {
        return new EventResponse(e.getId(), e.getName(), e.getTotalSeats(), e.getAvailableSeats(), e.getStartTime());
    }
}
