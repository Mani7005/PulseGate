package com.pulsegate.booking.dto;

import com.pulsegate.booking.Booking;
import com.pulsegate.booking.BookingStatus;
import java.time.Instant;

public record BookingResponse(Long id, Long eventId, String userId, BookingStatus status, Instant createdAt) {
    public static BookingResponse from(Booking b) {
        return new BookingResponse(b.getId(), b.getEventId(), b.getUserId(), b.getStatus(), b.getCreatedAt());
    }
}
