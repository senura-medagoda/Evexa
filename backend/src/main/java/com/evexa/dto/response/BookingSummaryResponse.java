package com.evexa.dto.response;

import com.evexa.model.enums.BookingStatus;

import java.math.BigDecimal;
import java.time.Instant;

public record BookingSummaryResponse(
        Long id,
        Long eventId,
        String eventTitle,
        BookingStatus status,
        BigDecimal totalAmount,
        Instant expiresAt,
        Instant createdAt
) {
}