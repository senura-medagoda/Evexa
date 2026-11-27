package com.evexa;

import com.evexa.payment.RefundGateway;
import com.evexa.payment.RefundResult;

import java.math.BigDecimal;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/** Stands in for PayHere's refund API: records calls, and can be told to fail. */
public class FakeRefundGateway implements RefundGateway {

    private final List<String> refunded = new CopyOnWriteArrayList<>();
    private volatile boolean failing;

    @Override
    public RefundResult refund(String payHerePaymentId, BigDecimal amount, String reason) {
        if (failing) {
            return RefundResult.failure("Simulated PayHere outage");
        }
        refunded.add(payHerePaymentId);
        return RefundResult.success("refund-" + payHerePaymentId);
    }

    public List<String> refundedPayments() {
        return List.copyOf(refunded);
    }

    public void failRefunds(boolean failing) {
        this.failing = failing;
    }

    public void reset() {
        refunded.clear();
        failing = false;
    }
}