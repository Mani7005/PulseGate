package com.pulsegate.queue;

import com.pulsegate.queue.dto.QueueUpdate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Every tick: let the next batch out of each active queue, then broadcast the new state
 * to everyone watching that queue over WebSocket.
 */
@Component
public class AdmissionScheduler {

    private static final Logger log = LoggerFactory.getLogger(AdmissionScheduler.class);

    private final QueueService queue;
    private final SimpMessagingTemplate messaging;
    private final long tickMs;

    public AdmissionScheduler(QueueService queue, SimpMessagingTemplate messaging,
                              @Value("${pulsegate.queue.tick-ms:1000}") long tickMs) {
        this.queue = queue;
        this.messaging = messaging;
        this.tickMs = tickMs;
    }

    @Scheduled(fixedRateString = "${pulsegate.queue.tick-ms:1000}")
    public void tick() {
        for (Long quotaId : queue.activeQuotas()) {
            try {
                QueueUpdate before = queue.snapshot(quotaId);
                if (!before.soldOut() && before.waiting() > 0) {
                    int perTick = (int) Math.max(1, Math.round(queue.getAdmitRatePerSecond() * tickMs / 1000.0));
                    queue.admitNext(quotaId, perTick);
                }
                QueueUpdate after = queue.snapshot(quotaId);
                messaging.convertAndSend("/topic/queue/" + quotaId, after);
                if (after.waiting() == 0) {
                    queue.deactivate(quotaId);
                }
            } catch (Exception e) {
                log.warn("Admission tick failed for quota {}", quotaId, e);
            }
        }
    }
}
