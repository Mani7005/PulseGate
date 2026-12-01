package com.pulsegate.event.dto;

/**
 * The numbers that prove (or disprove) overselling.
 * redisSeats is null until the Redis inventory for this event has been loaded.
 */
public record EventStats(Long eventId, int totalSeats, int availableSeats,
                         long confirmedBookings, long oversold, Long redisSeats) {}
