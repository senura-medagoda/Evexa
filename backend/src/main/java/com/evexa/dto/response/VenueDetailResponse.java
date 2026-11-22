package com.evexa.dto.response;

import java.time.Instant;
import java.util.List;

public record VenueDetailResponse(
        Long id,
        String name,
        String address,
        String city,
        int capacity,
        List<SectionResponse> sections,
        Instant createdAt
) {
}