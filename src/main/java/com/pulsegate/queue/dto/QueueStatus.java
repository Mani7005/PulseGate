package com.pulsegate.queue.dto;

/** One user's place in one quota's queue. */
public record QueueStatus(
        Long quotaId,
        QueueState state,
        long ticket,            // queue number handed out on joining (1, 2, 3, ...)
        long position,          // 1 = next to be let in
        String token,           // only when ADMITTED
        long tokenExpiresInSeconds
) {
    public static QueueStatus waiting(Long quotaId, long ticket, long position) {
        return new QueueStatus(quotaId, QueueState.WAITING, ticket, position, null, 0);
    }

    public static QueueStatus admitted(Long quotaId, String token, long expiresIn) {
        return new QueueStatus(quotaId, QueueState.ADMITTED, 0, 0, token, expiresIn);
    }

    public static QueueStatus notInQueue(Long quotaId) {
        return new QueueStatus(quotaId, QueueState.NOT_IN_QUEUE, 0, 0, null, 0);
    }
}
