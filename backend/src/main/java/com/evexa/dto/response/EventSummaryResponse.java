package com.evexa.dto.response;

import com.evexa.model.enums.EventCategory;
import com.evexa.model.enums.EventStatus;

import java.time.Instant;

public record EventSummaryResponse(
        Long id,
        String title,
        EventCategory category,
        EventStatus status,
        Instant startTime,
        Instant endTime,
        String posterUrl,
        String venueName,
        String city
) {
}