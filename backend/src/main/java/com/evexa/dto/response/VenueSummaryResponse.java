package com.evexa.dto.response;

public record VenueSummaryResponse(
        Long id,
        String name,
        String address,
        String city
) {
}