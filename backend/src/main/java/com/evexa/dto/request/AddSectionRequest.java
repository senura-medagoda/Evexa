package com.evexa.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record AddSectionRequest(

        @NotBlank(message = "Name is required")
        @Size(max = 100, message = "Name must be at most 100 characters")
        String name,

        @NotNull(message = "Rows is required")
        @Min(value = 1, message = "Rows must be at least 1")
        @Max(value = 26, message = "Rows must be at most 26 (labels A to Z)")
        Integer rows,

        @NotNull(message = "Seats per row is required")
        @Min(value = 1, message = "Seats per row must be at least 1")
        @Max(value = 50, message = "Seats per row must be at most 50")
        Integer seatsPerRow
) {
}