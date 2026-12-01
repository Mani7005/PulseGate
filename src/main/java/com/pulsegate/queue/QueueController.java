package com.pulsegate.queue;

import com.pulsegate.queue.dto.QueueBookRequest;
import com.pulsegate.queue.dto.QueueStatus;
import com.pulsegate.queue.dto.QueueUpdate;
import com.pulsegate.ticket.dto.TicketView;
import jakarta.validation.Valid;
import java.security.Principal;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

/** The logged-in user is taken from the session, never from the request body. */
@RestController
@RequestMapping("/api/queue/{quotaId}")
public class QueueController {

    private final QueueService queue;

    public QueueController(QueueService queue) {
        this.queue = queue;
    }

    @PostMapping("/join")
    public QueueStatus join(@PathVariable Long quotaId, Principal user) {
        return queue.join(quotaId, user.getName());
    }

    @GetMapping("/status")
    public QueueStatus status(@PathVariable Long quotaId, Principal user) {
        return queue.status(quotaId, user.getName());
    }

    @GetMapping("/snapshot")
    public QueueUpdate snapshot(@PathVariable Long quotaId) {
        return queue.snapshot(quotaId);
    }

    @PostMapping("/book")
    @ResponseStatus(HttpStatus.CREATED)
    public TicketView book(@PathVariable Long quotaId, @Valid @RequestBody QueueBookRequest req, Principal user) {
        return queue.bookWithToken(quotaId, user.getName(), req.token(), req.passengers());
    }
}
