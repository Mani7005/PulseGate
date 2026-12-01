package com.pulsegate.booking;

import com.pulsegate.booking.dto.BookingResponse;
import com.pulsegate.common.AlreadyBookedException;
import com.pulsegate.common.BookingConflictException;
import com.pulsegate.common.NotFoundException;
import com.pulsegate.common.SoldOutException;
import com.pulsegate.event.Event;
import com.pulsegate.event.EventRepository;
import java.util.concurrent.ThreadLocalRandom;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class BookingService {

    private static final int MAX_OPTIMISTIC_ATTEMPTS = 3;

    private final EventRepository eventRepository;
    private final BookingRepository bookingRepository;
    private final RedisInventory inventory;
    private final TransactionTemplate tx;
    private final BookingMode defaultMode;

    public BookingService(EventRepository eventRepository,
                          BookingRepository bookingRepository,
                          RedisInventory inventory,
                          TransactionTemplate tx,
                          @Value("${pulsegate.booking.default-mode:REDIS}") BookingMode defaultMode) {
        this.eventRepository = eventRepository;
        this.bookingRepository = bookingRepository;
        this.inventory = inventory;
        this.tx = tx;
        this.defaultMode = defaultMode;
    }

    public BookingResponse book(Long eventId, String userId, BookingMode requestedMode) {
        BookingMode mode = requestedMode != null ? requestedMode : defaultMode;
        return switch (mode) {
            case NAIVE -> tx.execute(status -> bookNaive(eventId, userId));
            case PESSIMISTIC -> tx.execute(status -> bookPessimistic(eventId, userId));
            case OPTIMISTIC -> bookOptimistic(eventId, userId);
            case REDIS -> bookRedis(eventId, userId);
        };
    }

    /**
     * NAIVE (broken on purpose). Classic check-then-act race:
     * many requests read the same seat count, all pass the check,
     * and all write back "count - 1", overwriting each other (lost updates).
     */
    private BookingResponse bookNaive(Long eventId, String userId) {
        Event event = findEvent(eventId);
        int seats = event.getAvailableSeats();
        if (seats <= 0) {
            throw new SoldOutException(eventId);
        }
        simulateProcessing();
        eventRepository.overwriteAvailableSeats(eventId, seats - 1); // stale value written blindly
        return saveBooking(eventId, userId);
    }

    /**
     * PESSIMISTIC. SELECT ... FOR UPDATE locks the event row, so requests take turns.
     * Always correct, but every request waits in line while the lock is held.
     */
    private BookingResponse bookPessimistic(Long eventId, String userId) {
        Event event = eventRepository.findByIdForUpdate(eventId)
                .orElseThrow(() -> new NotFoundException("Event " + eventId + " not found"));
        if (event.getAvailableSeats() <= 0) {
            throw new SoldOutException(eventId);
        }
        simulateProcessing();
        event.decrementSeats();
        return saveBooking(eventId, userId);
    }

    /**
     * OPTIMISTIC. No lock while working. At commit Hibernate runs
     * "UPDATE ... WHERE id = ? AND version = ?"; if another request changed the row first,
     * zero rows match and we retry. Correct, but under heavy contention many requests
     * exhaust their retries, so seats can go UNSOLD even though people wanted them.
     */
    private BookingResponse bookOptimistic(Long eventId, String userId) {
        for (int attempt = 1; ; attempt++) {
            try {
                return tx.execute(status -> {
                    Event event = findEvent(eventId);
                    if (event.getAvailableSeats() <= 0) {
                        throw new SoldOutException(eventId);
                    }
                    simulateProcessing();
                    event.decrementSeats();
                    return saveBooking(eventId, userId);
                });
            } catch (OptimisticLockingFailureException e) {
                if (attempt >= MAX_OPTIMISTIC_ATTEMPTS) {
                    throw new BookingConflictException(eventId);
                }
                backoff(attempt);
            }
        }
    }

    /**
     * REDIS. Fast path + safety net:
     *  1. Atomic Lua script in Redis reserves the seat and records the user (no DB lock held).
     *  2. Database applies an atomic conditional decrement and inserts the booking;
     *     the CHECK and UNIQUE constraints catch anything Redis missed (e.g. after a Redis restart).
     *  3. If the database step fails, the Redis reservation is released (compensation).
     */
    private BookingResponse bookRedis(Long eventId, String userId) {
        RedisInventory.ReserveResult result = inventory.reserve(eventId, userId);
        if (result == RedisInventory.ReserveResult.NOT_LOADED) {
            Event event = findEvent(eventId);
            inventory.loadIfAbsent(eventId, event.getAvailableSeats());
            result = inventory.reserve(eventId, userId);
        }

        switch (result) {
            case SOLD_OUT -> throw new SoldOutException(eventId);
            case DUPLICATE -> throw new AlreadyBookedException(eventId, userId);
            case NOT_LOADED -> throw new IllegalStateException("Inventory for event " + eventId + " not loaded");
            case RESERVED -> { /* continue */ }
        }

        try {
            simulateProcessing();
            return tx.execute(status -> {
                if (eventRepository.decrementIfAvailable(eventId) == 0) {
                    throw new SoldOutException(eventId);
                }
                return saveBooking(eventId, userId);
            });
        } catch (RuntimeException e) {
            inventory.release(eventId, userId);
            throw e;
        }
    }

    private Event findEvent(Long eventId) {
        return eventRepository.findById(eventId)
                .orElseThrow(() -> new NotFoundException("Event " + eventId + " not found"));
    }

    private BookingResponse saveBooking(Long eventId, String userId) {
        // saveAndFlush so a UNIQUE violation surfaces here, inside the transaction
        return BookingResponse.from(bookingRepository.saveAndFlush(new Booking(eventId, userId)));
    }

    private void simulateProcessing() {
        sleep(20); // stands in for real work, e.g. a payment check
    }

    private void backoff(int attempt) {
        sleep(ThreadLocalRandom.current().nextLong(5, 25) * attempt);
    }

    private void sleep(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
