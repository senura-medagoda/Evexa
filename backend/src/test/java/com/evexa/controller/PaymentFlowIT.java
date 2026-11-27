package com.evexa.controller;

import com.evexa.AbstractBookingIT;
import com.evexa.model.enums.Role;
import com.evexa.payment.PayHereSigner;
import com.evexa.service.RefundService;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class PaymentFlowIT extends AbstractBookingIT {

    @Autowired
    private RefundService refundService;

    private String customer;
    private String organizer;
    private long eventId;
    private List<Long> seats;

    @BeforeEach
    void setUpEvent() throws Exception {
        organizer = tokenFor(Role.ORGANIZER, "org@example.com");
        customer = tokenFor(Role.CUSTOMER, "buyer@example.com");
        eventId = publishedEventWithSeats(organizer, "Rock Night");
        seats = seatIdsOf(eventId);
    }

    // ---------- checkout ----------

    @Test
    @DisplayName("checkout returns a correctly signed PayHere form and extends the hold")
    void checkout_returnsSignedForm() throws Exception {
        long bookingId = hold(customer, eventId, seats.subList(0, 2));

        String body = checkout(customer, bookingId)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.actionUrl").value("https://sandbox.payhere.lk/pay/checkout"))
                .andExpect(jsonPath("$.amount").value("10000.00"))
                .andExpect(jsonPath("$.fields.merchant_id").value(payHere.merchantId()))
                .andExpect(jsonPath("$.fields.currency").value("LKR"))
                .andExpect(jsonPath("$.fields.first_name").value("Test"))
                .andExpect(jsonPath("$.fields.last_name").value("CUSTOMER"))
                .andExpect(jsonPath("$.fields.email").value("buyer@example.com"))
                .andReturn().getResponse().getContentAsString();

        String orderId = JsonPath.read(body, "$.orderId");
        String hash = JsonPath.read(body, "$.fields.hash");
        assertThat(hash).isEqualTo(PayHereSigner.checkoutHash(
                payHere.merchantId(), orderId, new BigDecimal("10000.00"), "LKR", payHere.merchantSecret()));
        assertThat(body).doesNotContain(payHere.merchantSecret());

        assertThat(paymentStatus(orderId)).isEqualTo("PENDING");
        assertThat(count("SELECT COUNT(*) FROM bookings WHERE id = ? "
                + "AND expires_at > DATE_ADD(UTC_TIMESTAMP(6), INTERVAL 12 MINUTE)", bookingId)).isEqualTo(1);
        assertThat(count("SELECT COUNT(*) FROM event_seats WHERE booking_id = ? "
                + "AND held_until > DATE_ADD(UTC_TIMESTAMP(6), INTERVAL 12 MINUTE)", bookingId)).isEqualTo(2);
    }

    @Test
    @DisplayName("checking out twice reuses the pending payment")
    void checkout_twice_reusesPendingPayment() throws Exception {
        long bookingId = hold(customer, eventId, seats.subList(0, 1));

        String first = startCheckout(customer, bookingId);
        String second = startCheckout(customer, bookingId);

        assertThat(second).isEqualTo(first);
        assertThat(count("SELECT COUNT(*) FROM payments WHERE booking_id = ?", bookingId)).isEqualTo(1);
    }

    @Test
    @DisplayName("missing billing details are rejected")
    void checkout_missingBilling_returns400() throws Exception {
        long bookingId = hold(customer, eventId, seats.subList(0, 1));

        mockMvc.perform(post("/api/v1/bookings/{id}/checkout", bookingId)
                        .header(AUTH, bearer(customer))
                        .contentType(JSON)
                        .content("""
                                {"phone":"","address":"","city":""}"""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.phone").exists());
    }

    @Test
    @DisplayName("checkout of someone else's booking is a 404 and organizers cannot check out")
    void checkout_accessRules() throws Exception {
        long bookingId = hold(customer, eventId, seats.subList(0, 1));
        String other = tokenFor(Role.CUSTOMER, "other@example.com");

        checkout(other, bookingId).andExpect(status().isNotFound());
        checkout(organizer, bookingId).andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("an expired hold cannot be checked out")
    void checkout_expiredHold_returns422() throws Exception {
        long bookingId = hold(customer, eventId, seats.subList(0, 1));
        db.update(EXPIRE_BOOKING_SQL, bookingId);
        db.update(EXPIRE_SEATS_SQL, bookingId);

        checkout(customer, bookingId).andExpect(status().isUnprocessableEntity());
    }

    @Test
    @DisplayName("a booking allows only three payment attempts")
    void checkout_tooManyAttempts_returns422() throws Exception {
        long bookingId = hold(customer, eventId, seats.subList(0, 1));
        for (int attempt = 0; attempt < 3; attempt++) {
            String orderId = startCheckout(customer, bookingId);
            notifyPayHere(orderId, "-2").andExpect(status().isOk());
        }

        checkout(customer, bookingId).andExpect(status().isUnprocessableEntity());
    }

    // ---------- the webhook ----------

    @Test
    @DisplayName("a signed success notification confirms the booking, sells the seats and issues tickets")
    void notify_success_confirmsEverything() throws Exception {
        long bookingId = hold(customer, eventId, seats.subList(0, 2));

        String orderId = payInFull(customer, bookingId);

        assertThat(paymentStatus(orderId)).isEqualTo("SUCCEEDED");
        assertThat(bookingStatus(bookingId)).isEqualTo("CONFIRMED");
        assertThat(count("SELECT COUNT(*) FROM event_seats WHERE booking_id = ? AND status = 'SOLD'", bookingId))
                .isEqualTo(2);
        assertThat(count("SELECT COUNT(*) FROM tickets WHERE booking_id = ? AND status = 'ACTIVE'", bookingId))
                .isEqualTo(2);
        assertThat(db.queryForObject("SELECT gateway_reference FROM payments WHERE order_id = ?",
                String.class, orderId)).isEqualTo("PH-" + orderId);
        mockMvc.perform(get("/api/v1/bookings/{id}", bookingId).header(AUTH, bearer(customer)))
                .andExpect(jsonPath("$.status").value("CONFIRMED"));
    }

    @Test
    @DisplayName("the same notification delivered twice changes nothing the second time")
    void notify_duplicate_isIdempotent() throws Exception {
        long bookingId = hold(customer, eventId, seats.subList(0, 2));
        String orderId = payInFull(customer, bookingId);

        notifyPayHere(orderId, "2").andExpect(status().isOk());

        assertThat(count("SELECT COUNT(*) FROM tickets WHERE booking_id = ?", bookingId)).isEqualTo(2);
        assertThat(paymentStatus(orderId)).isEqualTo("SUCCEEDED");
    }

    @Test
    @DisplayName("a wrong signature is rejected and changes nothing")
    void notify_badSignature_returns400() throws Exception {
        long bookingId = hold(customer, eventId, seats.subList(0, 1));
        String orderId = startCheckout(customer, bookingId);

        notifyPayHere(orderId, amountOf(orderId), "LKR", "2", "not-the-real-secret")
                .andExpect(status().isBadRequest());

        assertThat(paymentStatus(orderId)).isEqualTo("PENDING");
        assertThat(bookingStatus(bookingId)).isEqualTo("PENDING");
    }

    @Test
    @DisplayName("a correctly signed notification with the wrong amount is rejected")
    void notify_amountMismatch_returns400() throws Exception {
        long bookingId = hold(customer, eventId, seats.subList(0, 1));
        String orderId = startCheckout(customer, bookingId);

        notifyPayHere(orderId, "1.00", "LKR", "2", payHere.merchantSecret())
                .andExpect(status().isBadRequest());

        assertThat(paymentStatus(orderId)).isEqualTo("PENDING");
        assertThat(bookingStatus(bookingId)).isEqualTo("PENDING");
    }

    @Test
    @DisplayName("a signed notification for an unknown order is acknowledged and ignored")
    void notify_unknownOrder_isIgnored() throws Exception {
        notifyPayHere("EVX-UNKNOWN", "10.00", "LKR", "2", payHere.merchantSecret())
                .andExpect(status().isOk());

        assertThat(count("SELECT COUNT(*) FROM payments")).isZero();
    }

    @Test
    @DisplayName("a failed payment keeps the booking pending and the customer can try again")
    void notify_failed_allowsRetry() throws Exception {
        long bookingId = hold(customer, eventId, seats.subList(0, 2));
        String first = startCheckout(customer, bookingId);

        notifyPayHere(first, "-2").andExpect(status().isOk());

        assertThat(paymentStatus(first)).isEqualTo("FAILED");
        assertThat(bookingStatus(bookingId)).isEqualTo("PENDING");

        String second = startCheckout(customer, bookingId);
        assertThat(second).isNotEqualTo(first);
        notifyPayHere(second, "2").andExpect(status().isOk());
        assertThat(bookingStatus(bookingId)).isEqualTo("CONFIRMED");
        assertThat(paymentStatus(second)).isEqualTo("SUCCEEDED");
    }

    // ---------- refunds ----------

    @Test
    @DisplayName("a payment that arrives after the hold ended is refunded, not confirmed")
    void notify_afterHoldExpired_isRefunded() throws Exception {
        long bookingId = hold(customer, eventId, seats.subList(0, 2));
        String orderId = startCheckout(customer, bookingId);
        db.update(EXPIRE_BOOKING_SQL, bookingId);
        db.update(EXPIRE_SEATS_SQL, bookingId);

        notifyPayHere(orderId, "2").andExpect(status().isOk());

        assertThat(paymentStatus(orderId)).isEqualTo("REFUND_PENDING");
        assertThat(bookingStatus(bookingId)).isEqualTo("PENDING");
        assertThat(count("SELECT COUNT(*) FROM tickets")).isZero();
        assertThat(count("SELECT COUNT(*) FROM event_seats WHERE status = 'SOLD'")).isZero();

        assertThat(refundService.processPendingRefunds()).isEqualTo(1);

        assertThat(paymentStatus(orderId)).isEqualTo("REFUNDED");
        assertThat(refundGateway.refundedPayments()).containsExactly("PH-" + orderId);
    }

    @Test
    @DisplayName("a second payment for an already paid booking is refunded")
    void notify_duplicatePayment_isRefunded() throws Exception {
        long bookingId = hold(customer, eventId, seats.subList(0, 2));
        payInFull(customer, bookingId);
        db.update("INSERT INTO payments (booking_id, order_id, amount, currency, status, refund_attempts, "
                + "created_at, updated_at) VALUES (?, 'EVX-DUP-1', 10000.00, 'LKR', 'PENDING', 0, "
                + "UTC_TIMESTAMP(6), UTC_TIMESTAMP(6))", bookingId);

        notifyPayHere("EVX-DUP-1", "2").andExpect(status().isOk());

        assertThat(paymentStatus("EVX-DUP-1")).isEqualTo("REFUND_PENDING");
        assertThat(bookingStatus(bookingId)).isEqualTo("CONFIRMED");
        assertThat(count("SELECT COUNT(*) FROM tickets WHERE booking_id = ?", bookingId)).isEqualTo(2);
    }

    @Test
    @DisplayName("failed refunds are retried and finally flagged for manual review")
    void refund_failures_areRetriedThenGiveUp() throws Exception {
        long bookingId = hold(customer, eventId, seats.subList(0, 1));
        String orderId = startCheckout(customer, bookingId);
        db.update(EXPIRE_BOOKING_SQL, bookingId);
        db.update(EXPIRE_SEATS_SQL, bookingId);
        notifyPayHere(orderId, "2").andExpect(status().isOk());
        refundGateway.failRefunds(true);

        for (int attempt = 1; attempt <= 4; attempt++) {
            assertThat(refundService.processPendingRefunds()).isZero();
            assertThat(paymentStatus(orderId)).isEqualTo("REFUND_PENDING");
        }
        refundService.processPendingRefunds();

        assertThat(paymentStatus(orderId)).isEqualTo("REFUND_FAILED");
        assertThat(count("SELECT refund_attempts FROM payments WHERE order_id = ?", orderId)).isEqualTo(5);
        assertThat(refundService.processPendingRefunds()).isZero();
    }
}