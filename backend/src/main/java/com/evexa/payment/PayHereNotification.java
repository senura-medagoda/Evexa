package com.evexa.payment;

/** The fields of PayHere's notify POST that we use. Amount and currency stay as the exact strings received. */
public record PayHereNotification(
        String merchantId,
        String orderId,
        String paymentId,
        String amount,
        String currency,
        String statusCode,
        String signature,
        String statusMessage
) {
}