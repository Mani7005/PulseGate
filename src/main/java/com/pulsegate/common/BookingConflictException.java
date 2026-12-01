package com.pulsegate.common;

public class BookingConflictException extends RuntimeException {
    public BookingConflictException(Long eventId) {
        super("Too many concurrent bookings for event " + eventId + ", please retry");
    }
}
