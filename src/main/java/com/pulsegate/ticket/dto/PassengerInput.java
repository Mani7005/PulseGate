package com.pulsegate.ticket.dto;

import com.pulsegate.rail.BerthPreference;
import com.pulsegate.ticket.Gender;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record PassengerInput(
        @NotBlank @Size(min = 2, max = 60) String name,
        @Min(1) @Max(125) int age,
        @NotNull Gender gender,
        BerthPreference preference
) {}
