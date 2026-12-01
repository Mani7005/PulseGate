package com.pulsegate.event;

import com.pulsegate.booking.BookingRepository;
import com.pulsegate.booking.RedisInventory;
import com.pulsegate.common.NotFoundException;
import com.pulsegate.event.dto.CreateEventRequest;
import com.pulsegate.event.dto.EventResponse;
import com.pulsegate.event.dto.EventStats;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class EventService {

    private final EventRepository eventRepository;
    private final BookingRepository bookingRepository;
    private final RedisInventory inventory;

    public EventService(EventRepository eventRepository, BookingRepository bookingRepository,
                        RedisInventory inventory) {
        this.eventRepository = eventRepository;
        this.bookingRepository = bookingRepository;
        this.inventory = inventory;
    }

    @Transactional
    public EventResponse create(CreateEventRequest req) {
        Event saved = eventRepository.save(new Event(req.name(), req.totalSeats(), req.startTime()));
        return EventResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public List<EventResponse> list() {
        return eventRepository.findAll().stream().map(EventResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public EventResponse get(Long id) {
        return EventResponse.from(find(id));
    }

    @Transactional(readOnly = true)
    public EventStats stats(Long id) {
        Event e = find(id);
        long confirmed = bookingRepository.countByEventId(id);
        long oversold = Math.max(0, confirmed - e.getTotalSeats());
        return new EventStats(id, e.getTotalSeats(), e.getAvailableSeats(), confirmed, oversold,
                inventory.remainingSeats(id));
    }

    private Event find(Long id) {
        return eventRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Event " + id + " not found"));
    }
}
