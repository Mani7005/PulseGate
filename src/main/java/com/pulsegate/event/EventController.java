package com.pulsegate.event;

import com.pulsegate.event.dto.CreateEventRequest;
import com.pulsegate.event.dto.EventResponse;
import com.pulsegate.event.dto.EventStats;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/events")
public class EventController {

    private final EventService eventService;

    public EventController(EventService eventService) {
        this.eventService = eventService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public EventResponse create(@Valid @RequestBody CreateEventRequest req) {
        return eventService.create(req);
    }

    @GetMapping
    public List<EventResponse> list() {
        return eventService.list();
    }

    @GetMapping("/{id}")
    public EventResponse get(@PathVariable Long id) {
        return eventService.get(id);
    }

    @GetMapping("/{id}/stats")
    public EventStats stats(@PathVariable Long id) {
        return eventService.stats(id);
    }
}
