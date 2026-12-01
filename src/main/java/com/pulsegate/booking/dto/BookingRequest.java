package com.pulsegate.booking.dto;

import jakarta.validation.constraints.NotBlank;

// userId comes from the request body for now; Phase 3 takes it from the JWT instead.
public record BookingRequest(@NotBlank String userId) {}
