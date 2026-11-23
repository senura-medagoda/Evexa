package com.evexa.payment;

import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Sandbox gateway. The payment token decides the outcome:
 * tok_success approves, tok_declined declines, tok_outage simulates a provider outage,
 * anything else is rejected as invalid. It also records refunds so tests can check them.
 */
@Component
public class MockPaymentGateway implements PaymentGateway {

    public static final String TOKEN_SUCCESS = "tok_success";
    public static final String TOKEN_DECLINED = "tok_declined";
    public static final String TOKEN_OUTAGE = "tok_outage";

    private final List<String> refunds = new CopyOnWriteArrayList<>();
    private volatile Runnable beforeChargeHook = () -> { };

    @Override
    public PaymentResult charge(ChargeRequest request) {
        beforeChargeHook.run();
        return switch (request.paymentToken()) {
            case TOKEN_SUCCESS -> PaymentResult.approved("mock_" + UUID.randomUUID());
            case TOKEN_DECLINED -> PaymentResult.declined("The card was declined.");
            case TOKEN_OUTAGE -> throw new PaymentGatewayException("Mock payment provider outage");
            default -> PaymentResult.declined("Invalid payment token.");
        };
    }

    @Override
    public void refund(String gatewayReference) {
        refunds.add(gatewayReference);
    }

    /** Gateway references that have been refunded (for tests). */
    public List<String> refundedReferences() {
        return List.copyOf(refunds);
    }

    /** Runs just before every charge. Tests use it to simulate "something happens while the provider works". */
    public void setBeforeChargeHook(Runnable hook) {
        this.beforeChargeHook = hook;
    }

    public void reset() {
        refunds.clear();
        this.beforeChargeHook = () -> { };
    }
}