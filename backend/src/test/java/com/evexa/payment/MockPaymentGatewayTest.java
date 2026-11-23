package com.evexa.payment;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MockPaymentGatewayTest {

    private final MockPaymentGateway gateway = new MockPaymentGateway();

    private static ChargeRequest request(String token) {
        return new ChargeRequest(new BigDecimal("100.00"), "LKR", token, "ref-1");
    }

    @Test
    @DisplayName("the success token is approved with a gateway reference")
    void successToken_isApproved() {
        PaymentResult result = gateway.charge(request(MockPaymentGateway.TOKEN_SUCCESS));

        assertThat(result.success()).isTrue();
        assertThat(result.gatewayReference()).startsWith("mock_");
        assertThat(result.failureReason()).isNull();
    }

    @Test
    @DisplayName("the declined token is declined with a reason")
    void declinedToken_isDeclined() {
        PaymentResult result = gateway.charge(request(MockPaymentGateway.TOKEN_DECLINED));

        assertThat(result.success()).isFalse();
        assertThat(result.failureReason()).contains("declined");
    }

    @Test
    @DisplayName("an unknown token is rejected as invalid")
    void unknownToken_isInvalid() {
        PaymentResult result = gateway.charge(request("tok_something_else"));

        assertThat(result.success()).isFalse();
        assertThat(result.failureReason()).contains("Invalid");
    }

    @Test
    @DisplayName("the outage token simulates a provider outage")
    void outageToken_throws() {
        assertThatThrownBy(() -> gateway.charge(request(MockPaymentGateway.TOKEN_OUTAGE)))
                .isInstanceOf(PaymentGatewayException.class);
    }

    @Test
    @DisplayName("refunds are recorded and can be reset")
    void refund_isRecorded() {
        gateway.refund("mock_abc");

        assertThat(gateway.refundedReferences()).containsExactly("mock_abc");

        gateway.reset();
        assertThat(gateway.refundedReferences()).isEmpty();
    }

    @Test
    @DisplayName("the before-charge hook runs before each charge")
    void beforeChargeHook_runsBeforeCharge() {
        AtomicBoolean called = new AtomicBoolean(false);
        gateway.setBeforeChargeHook(() -> called.set(true));

        gateway.charge(request(MockPaymentGateway.TOKEN_SUCCESS));

        assertThat(called).isTrue();
    }
}