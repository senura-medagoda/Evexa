package com.evexa.dto.response;

public record SectionResponse(
        Long id,
        String name,
        int rowCount,
        int seatsPerRow,
        int seatCount
) {
}