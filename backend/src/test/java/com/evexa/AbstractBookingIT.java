package com.evexa;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.ResultActions;

import java.util.List;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Helpers for the booking integration tests. */
public abstract class AbstractBookingIT extends AbstractApiIT {

    @Autowired
    protected JdbcTemplate db;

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

    protected ResultActions pay(String customerToken, long bookingId, String idempotencyKey, String paymentToken)
            throws Exception {
        return mockMvc.perform(post("/api/v1/bookings/{id}/pay", bookingId)
                .header(AUTH, bearer(customerToken))
                .header("Idempotency-Key", idempotencyKey)
                .contentType(JSON)
                .content("""
                        {"paymentToken":"%s"}""".formatted(paymentToken)));
    }

    protected int count(String sql, Object... args) {
        Integer value = db.queryForObject(sql, Integer.class, args);
        return value == null ? 0 : value;
    }
}