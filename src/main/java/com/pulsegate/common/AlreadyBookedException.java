package com.pulsegate.common;

public class AlreadyBookedException extends RuntimeException {
    public AlreadyBookedException(Long eventId, String userId) {
        super("User " + userId + " has already booked event " + eventId);
    }
}
