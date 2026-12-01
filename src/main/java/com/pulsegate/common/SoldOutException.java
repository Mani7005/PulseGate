package com.pulsegate.common;

public class SoldOutException extends RuntimeException {
    public SoldOutException(Long eventId) {
        super("Event " + eventId + " is sold out");
    }
}
