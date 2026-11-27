package com.evexa.dto.response;

import java.time.Instant;
import java.util.Map;

/** Everything a frontend needs to POST the customer to PayHere. */
public record CheckoutResponse(
        String actionUrl,
        String method,
        String orderId,
        String amount,
        String currency,
        Instant holdExpiresAt,
        Map<String, String> fields
) {
}