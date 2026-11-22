package com.evexa.dto.request;

import com.evexa.model.enums.EventCategory;

import java.time.Instant;

public record EventSearchCriteria(
        String query,
        EventCategory category,
        String city,
        Instant from,
        Instant to
) {
}