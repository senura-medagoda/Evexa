package com.evexa.controller;

import com.evexa.AbstractBookingIT;
import com.evexa.model.enums.Role;
import com.evexa.service.RefundService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class CancellationIT extends AbstractBookingIT {

    @Autowired
    private RefundService refundService;

    private String organizer;
    private String customer;
    private long eventId;
    private List<Long> seats;

    @BeforeEach
    void setUpEvent() throws Exception {
        organizer = tokenFor(Role.ORGANIZER, "org@example.com");
        customer = tokenFor(Role.CUSTOMER, "buyer@example.com");
        eventId = publishedEventWithSeats(organizer, "Rock Night");
        seats = seatIdsOf(eventId);
    }

    private org.springframework.test.web.servlet.ResultActions cancel(String token, long bookingId)
            throws Exception {
        return mockMvc.perform(post("/api/v1/bookings/{id}/cancel", bookingId).header(AUTH, bearer(token)));
    }

    @Test
    @DisplayName("cancelling a paid booking frees the seats, voids the tickets and refunds the payment")
    void customerCancel_refundsAndReleases() throws Exception {
        long bookingId = hold(customer, eventId, seats.subList(0, 2));
        String orderId = payInFull(customer, bookingId);

        cancel(customer, bookingId)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));

        assertThat(count("SELECT COUNT(*) FROM event_seats WHERE event_id = ? AND status = 'AVAILABLE'", eventId))
                .isEqualTo(10);
        assertThat(count("SELECT COUNT(*) FROM tickets WHERE booking_id = ? AND status = 'CANCELLED'", bookingId))
                .isEqualTo(2);
        assertThat(paymentStatus(orderId)).isEqualTo("REFUND_PENDING");

        assertThat(refundService.processPendingRefunds()).isEqualTo(1);
        assertThat(paymentStatus(orderId)).isEqualTo("REFUNDED");
        assertThat(refundGateway.refundedPayments()).containsExactly("PH-" + orderId);

        // the freed seats can be booked by someone else
        String other = tokenFor(Role.CUSTOMER, "other@example.com");
        hold(other, eventId, seats.subList(0, 2));
    }

    @Test
    @DisplayName("cancelling inside the cut-off window is refused")
    void cancel_insideCutoff_returns422() throws Exception {
        long bookingId = hold(customer, eventId, seats.subList(0, 1));
        payInFull(customer, bookingId);
        shiftEvent(eventId, 5, 8);

        cancel(customer, bookingId).andExpect(status().isUnprocessableEntity());

        assertThat(bookingStatus(bookingId)).isEqualTo("CONFIRMED");
    }

    @Test
    @DisplayName("an unpaid booking cannot be cancelled this way, and neither can someone else's")
    void cancel_unpaidOrForeign() throws Exception {
        long bookingId = hold(customer, eventId, seats.subList(0, 1));
        String other = tokenFor(Role.CUSTOMER, "other@example.com");

        cancel(customer, bookingId).andExpect(status().isUnprocessableEntity());
        cancel(other, bookingId).andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("a booking with a checked-in ticket cannot be cancelled, and nothing is half-cancelled")
    void cancel_afterCheckIn_isRolledBack() throws Exception {
        long bookingId = hold(customer, eventId, seats.subList(0, 2));
        payInFull(customer, bookingId);
        db.update("UPDATE tickets SET status = 'USED', used_at = UTC_TIMESTAMP(6) "
                + "WHERE booking_id = ? ORDER BY id LIMIT 1", bookingId);

        cancel(customer, bookingId).andExpect(status().isUnprocessableEntity());

        assertThat(bookingStatus(bookingId)).isEqualTo("CONFIRMED");
        assertThat(count("SELECT COUNT(*) FROM tickets WHERE booking_id = ? AND status = 'ACTIVE'", bookingId))
                .isEqualTo(1);
    }

    @Test
    @DisplayName("cancelling twice is refused")
    void cancel_twice_returns422() throws Exception {
        long bookingId = hold(customer, eventId, seats.subList(0, 1));
        payInFull(customer, bookingId);
        cancel(customer, bookingId).andExpect(status().isOk());

        cancel(customer, bookingId).andExpect(status().isUnprocessableEntity());
    }

    @Test
    @DisplayName("when an organizer cancels an event, paid bookings are refunded and unpaid holds released")
    void organizerCancelsEvent() throws Exception {
        long paidBooking = hold(customer, eventId, seats.subList(0, 2));
        String orderId = payInFull(customer, paidBooking);
        String other = tokenFor(Role.CUSTOMER, "other@example.com");
        long pendingBooking = hold(other, eventId, seats.subList(2, 3));

        mockMvc.perform(post("/api/v1/organizer/events/{id}/cancel", eventId).header(AUTH, bearer(organizer)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));

        assertThat(bookingStatus(paidBooking)).isEqualTo("CANCELLED");
        assertThat(bookingStatus(pendingBooking)).isEqualTo("CANCELLED");
        assertThat(paymentStatus(orderId)).isEqualTo("REFUND_PENDING");
        assertThat(count("SELECT COUNT(*) FROM event_seats WHERE event_id = ? AND status <> 'AVAILABLE'", eventId))
                .isZero();

        assertThat(refundService.processPendingRefunds()).isEqualTo(1);
        assertThat(paymentStatus(orderId)).isEqualTo("REFUNDED");
    }

    @Test
    @DisplayName("an event with a checked-in ticket cannot be cancelled, and stays published")
    void organizerCancel_withCheckedInTicket_isRolledBack() throws Exception {
        long bookingId = hold(customer, eventId, seats.subList(0, 1));
        payInFull(customer, bookingId);
        db.update("UPDATE tickets SET status = 'USED', used_at = UTC_TIMESTAMP(6) WHERE booking_id = ?", bookingId);

        mockMvc.perform(post("/api/v1/organizer/events/{id}/cancel", eventId).header(AUTH, bearer(organizer)))
                .andExpect(status().isUnprocessableEntity());

        assertThat(db.queryForObject("SELECT status FROM events WHERE id = ?", String.class, eventId))
                .isEqualTo("PUBLISHED");
        assertThat(bookingStatus(bookingId)).isEqualTo("CONFIRMED");
    }
}