package com.evexa.dto.request;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public record HoldSeatsRequest(

        @NotNull(message = "Event is required")
        Long eventId,

        @NotEmpty(message = "Select at least one seat")
        @Size(max = 50, message = "Too many seats selected")
        List<@NotNull(message = "Seat id is required") Long> seatIds
) {
}