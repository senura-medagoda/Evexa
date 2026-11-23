package com.evexa.payment;

import java.math.BigDecimal;

public record ChargeRequest(
        BigDecimal amount,
        String currency,
        String paymentToken,
        String reference
) {
}