package com.evexa.dto.response;

import com.evexa.model.enums.TicketStatus;

import java.time.Instant;

public record TicketResponse(
        Long id,
        Long bookingId,
        Long eventId,
        String eventTitle,
        Instant eventStartTime,
        String sectionName,
        String rowLabel,
        int seatNumber,
        String categoryName,
        String code,
        TicketStatus status,
        Instant usedAt
) {
}