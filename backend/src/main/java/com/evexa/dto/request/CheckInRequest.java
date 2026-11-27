package com.evexa.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CheckInRequest(

        @NotNull(message = "Event is required")
        Long eventId,

        @NotBlank(message = "Ticket code is required")
        @Size(max = 64, message = "Ticket code is too long")
        String code
) {
}