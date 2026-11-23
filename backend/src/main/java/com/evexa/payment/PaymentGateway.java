package com.evexa.payment;

/**
 * Port to an external payment provider. Today there is only the sandbox implementation;
 * a real provider (PayHere, Stripe...) would be a second implementation of this interface.
 */
public interface PaymentGateway {

    PaymentResult charge(ChargeRequest request);

    void refund(String gatewayReference);
}