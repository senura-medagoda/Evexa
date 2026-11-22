package com.evexa.dto.response;

import com.evexa.model.enums.EventCategory;
import com.evexa.model.enums.EventStatus;

import java.time.Instant;
import java.util.List;

public record EventDetailResponse(
        Long id,
        String title,
        String description,
        EventCategory category,
        EventStatus status,
        Instant startTime,
        Instant endTime,
        String posterUrl,
        VenueSummaryResponse venue,
        String organizerName,
        List<TicketCategoryResponse> categories,
        Instant createdAt
) {
}