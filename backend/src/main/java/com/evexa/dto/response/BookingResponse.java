package com.evexa.dto.response;

import com.evexa.model.enums.BookingStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record BookingResponse(
        Long id,
        Long eventId,
        String eventTitle,
        BookingStatus status,
        BigDecimal totalAmount,
        String currency,
        Instant expiresAt,
        Instant confirmedAt,
        List<BookingItemResponse> items,
        Instant createdAt
) {
}