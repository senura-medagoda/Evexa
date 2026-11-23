package com.evexa.payment;

public record PaymentResult(boolean success, String gatewayReference, String failureReason) {

    public static PaymentResult approved(String gatewayReference) {
        return new PaymentResult(true, gatewayReference, null);
    }

    public static PaymentResult declined(String failureReason) {
        return new PaymentResult(false, null, failureReason);
    }
}