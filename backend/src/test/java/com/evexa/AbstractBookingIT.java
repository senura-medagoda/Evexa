package com.evexa;

import com.evexa.payment.PayHereProperties;
import com.evexa.payment.PayHereSigner;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.ResultActions;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Objects;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Helpers for the booking, payment, ticket and cancellation integration tests. */
public abstract class AbstractBookingIT extends AbstractApiIT {

    protected static final String BILLING = """
            {"phone":"0771234567","address":"1 Galle Road","city":"Colombo"}""";

    /** Moves a booking's hold one hour into the past, as if the customer waited too long. */
    protected static final String EXPIRE_BOOKING_SQL =
            "UPDATE bookings SET expires_at = DATE_SUB(expires_at, INTERVAL 1 HOUR) WHERE id = ?";
    protected static final String EXPIRE_SEATS_SQL =
            "UPDATE event_seats SET held_until = DATE_SUB(held_until, INTERVAL 1 HOUR) "
                    + "WHERE booking_id = ? AND status = 'HELD'";

    @Autowired
    protected JdbcTemplate db;
    @Autowired
    protected PayHereProperties payHere;
    @Autowired
    protected FakeRefundGateway refundGateway;

    @BeforeEach
    void resetRefundGateway() {
        refundGateway.reset();
    }

    // ---------- events and holds ----------

    /** A published event with 10 seats (2 rows of 5), each costing 5000.00. */
    protected long publishedEventWithSeats(String organizerToken, String title) throws Exception {
        return publishedEvent(organizerToken, title, "CONCERT", "Colombo", futureStart());
    }

    protected List<Long> seatIdsOf(long eventId) {
        return db.queryForList(
                "SELECT id FROM event_seats WHERE event_id = ? ORDER BY venue_seat_id", Long.class, eventId);
    }

    protected static String holdJson(long eventId, List<Long> seatIds) {
        return """
                {"eventId":%d,"seatIds":%s}""".formatted(eventId, seatIds);
    }

    /** Holds the seats, asserts success and returns the booking id. */
    protected long hold(String customerToken, long eventId, List<Long> seatIds) throws Exception {
        String body = mockMvc.perform(post("/api/v1/bookings")
                        .header(AUTH, bearer(customerToken))
                        .contentType(JSON)
                        .content(holdJson(eventId, seatIds)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return id(body);
    }

    // ---------- PayHere ----------

    protected ResultActions checkout(String customerToken, long bookingId) throws Exception {
        return mockMvc.perform(post("/api/v1/bookings/{id}/checkout", bookingId)
                .header(AUTH, bearer(customerToken))
                .contentType(JSON)
                .content(BILLING));
    }

    /** Runs a successful checkout and returns the order id. */
    protected String startCheckout(String customerToken, long bookingId) throws Exception {
        String body = checkout(customerToken, bookingId)
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.orderId");
    }

    /** What PayHere would POST to our notify_url, correctly signed with the merchant secret. */
    protected ResultActions notifyPayHere(String orderId, String statusCode) throws Exception {
        return notifyPayHere(orderId, amountOf(orderId), "LKR", statusCode, payHere.merchantSecret());
    }

    protected ResultActions notifyPayHere(String orderId, String amount, String currency, String statusCode,
                                          String secret) throws Exception {
        String signature = PayHereSigner.notifySignature(
                payHere.merchantId(), orderId, amount, currency, statusCode, secret);
        return mockMvc.perform(post("/api/v1/payments/payhere/notify")
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .param("merchant_id", payHere.merchantId())
                .param("order_id", orderId)
                .param("payment_id", "PH-" + orderId)
                .param("payhere_amount", amount)
                .param("payhere_currency", currency)
                .param("status_code", statusCode)
                .param("md5sig", signature)
                .param("status_message", "test"));
    }

    /** Checkout + a successful PayHere notification. Returns the order id. */
    protected String payInFull(String customerToken, long bookingId) throws Exception {
        String orderId = startCheckout(customerToken, bookingId);
        notifyPayHere(orderId, "2").andExpect(status().isOk());
        return orderId;
    }

    protected String amountOf(String orderId) {
        BigDecimal amount = db.queryForObject(
                "SELECT amount FROM payments WHERE order_id = ?", BigDecimal.class, orderId);
        return Objects.requireNonNull(amount).setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    protected String paymentStatus(String orderId) {
        return db.queryForObject("SELECT status FROM payments WHERE order_id = ?", String.class, orderId);
    }

    protected String bookingStatus(long bookingId) {
        return db.queryForObject("SELECT status FROM bookings WHERE id = ?", String.class, bookingId);
    }

    protected String firstTicketCode(long bookingId) {
        return db.queryForObject(
                "SELECT code FROM tickets WHERE booking_id = ? ORDER BY id LIMIT 1", String.class, bookingId);
    }

    /** Moves the event's start and end relative to now (negative = past). */
    protected void shiftEvent(long eventId, int startOffsetHours, int endOffsetHours) {
        db.update("UPDATE events SET start_time = DATE_ADD(UTC_TIMESTAMP(6), INTERVAL ? HOUR), "
                        + "end_time = DATE_ADD(UTC_TIMESTAMP(6), INTERVAL ? HOUR) WHERE id = ?",
                startOffsetHours, endOffsetHours, eventId);
    }

    protected int count(String sql, Object... args) {
        Integer value = db.queryForObject(sql, Integer.class, args);
        return value == null ? 0 : value;
    }
}