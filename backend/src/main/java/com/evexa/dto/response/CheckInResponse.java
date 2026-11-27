package com.evexa.dto.response;

import java.time.Instant;

public record CheckInResponse(
        Long ticketId,
        String eventTitle,
        String sectionName,
        String rowLabel,
        int seatNumber,
        String categoryName,
        Instant checkedInAt
) {
}