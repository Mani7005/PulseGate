package com.pulsegate.booking;

import com.pulsegate.booking.dto.BookingRequest;
import com.pulsegate.booking.dto.BookingResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/events/{eventId}/bookings")
public class BookingController {

    private final BookingService bookingService;

    public BookingController(BookingService bookingService) {
        this.bookingService = bookingService;
    }

    /** ?mode=NAIVE|PESSIMISTIC|OPTIMISTIC|REDIS (optional; defaults to pulsegate.booking.default-mode) */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public BookingResponse book(@PathVariable Long eventId,
                                @RequestParam(required = false) BookingMode mode,
                                @Valid @RequestBody BookingRequest req) {
        return bookingService.book(eventId, req.userId(), mode);
    }
}
