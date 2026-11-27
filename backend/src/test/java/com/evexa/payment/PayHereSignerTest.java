package com.evexa.payment;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class PayHereSignerTest {

    private static final String MERCHANT_ID = "1211149";
    private static final String SECRET = "MySecret";

    @Test
    @DisplayName("checkout hash matches an independently computed value")
    void checkoutHash_knownVector() {
        String hash = PayHereSigner.checkoutHash(MERCHANT_ID, "EVX-1", new BigDecimal("1000"), "LKR", SECRET);

        assertThat(hash).isEqualTo("CB3C139B165E8676F24BFBCA72785964");
    }

    @Test
    @DisplayName("the amount is always formatted with two decimals before hashing")
    void checkoutHash_formatsAmount() {
        assertThat(PayHereSigner.checkoutHash(MERCHANT_ID, "EVX-1", new BigDecimal("1000.0"), "LKR", SECRET))
                .isEqualTo(PayHereSigner.checkoutHash(MERCHANT_ID, "EVX-1", new BigDecimal("1000.00"), "LKR", SECRET));
    }

    @Test
    @DisplayName("notification signature matches an independently computed value")
    void notifySignature_knownVector() {
        String signature = PayHereSigner.notifySignature(MERCHANT_ID, "EVX-1", "1000.00", "LKR", "2", SECRET);

        assertThat(signature).isEqualTo("D8899D7AF65C5CD5AC6C54CA4FAAE731");
    }

    @Test
    @DisplayName("the status code is part of the signature, so a failure cannot be replayed as a success")
    void notifySignature_dependsOnStatusCode() {
        assertThat(PayHereSigner.notifySignature(MERCHANT_ID, "EVX-1", "1000.00", "LKR", "-2", SECRET))
                .isNotEqualTo(PayHereSigner.notifySignature(MERCHANT_ID, "EVX-1", "1000.00", "LKR", "2", SECRET));
    }

    @Test
    @DisplayName("matches ignores case and surrounding spaces but rejects different values")
    void matches() {
        assertThat(PayHereSigner.matches("ABC123", " abc123 ")).isTrue();
        assertThat(PayHereSigner.matches("ABC123", "ABC124")).isFalse();
        assertThat(PayHereSigner.matches("ABC123", null)).isFalse();
    }
}