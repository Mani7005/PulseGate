package com.pulsegate.queue.dto;

/**
 * Broadcast to everyone watching a quota's queue, once per scheduler tick.
 *
 * Instead of pushing a personal message to every waiting user (O(n) messages per tick),
 * the server broadcasts ONE message with admittedUpTo. Each browser knows its own ticket
 * number, so it computes its position locally: position = ticket - admittedUpTo.
 */
public record QueueUpdate(
        Long quotaId,
        long waiting,
        long admittedUpTo,
        long admittedCount,
        int admitRatePerSecond,
        Long remainingSeats,
        boolean soldOut,
        long serverTime
) {}
