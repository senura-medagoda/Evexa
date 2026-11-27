package com.evexa.payment;

public record RefundResult(boolean success, String reference, String message) {

    public static RefundResult success(String reference) {
        return new RefundResult(true, reference, "Refunded");
    }

    public static RefundResult failure(String message) {
        return new RefundResult(false, null, message);
    }
}