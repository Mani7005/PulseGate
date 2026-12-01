package com.pulsegate.event.dto;

import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;

public record CreateEventRequest(
        @NotBlank String name,
        @Min(1) int totalSeats,
        @NotNull @Future Instant startTime
) {}
