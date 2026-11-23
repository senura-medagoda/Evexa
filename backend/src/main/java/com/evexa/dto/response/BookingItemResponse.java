package com.evexa.dto.response;

import java.math.BigDecimal;

public record BookingItemResponse(
        Long id,
        Long eventSeatId,
        String sectionName,
        String rowLabel,
        int seatNumber,
        String categoryName,
        BigDecimal price
) {
}