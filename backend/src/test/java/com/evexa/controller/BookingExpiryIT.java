package com.evexa.controller;

import com.evexa.AbstractBookingIT;
import com.evexa.model.enums.Role;
import com.evexa.payment.MockPaymentGateway;
import com.evexa.service.BookingExpiryService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class BookingExpiryIT extends AbstractBookingIT {

    private static final String EXPIRE_BOOKING_SQL =
            "UPDATE bookings SET expires_at = DATE_SUB(expires_at, INTERVAL 1 HOUR) WHERE id = ?";
    private static final String EXPIRE_SEATS_SQL =
            "UPDATE event_seats SET held_until = DATE_SUB(held_until, INTERVAL 1 HOUR) WHERE booking_id = ?";

    @Autowired
    private BookingExpiryService expiryService;
    @Autowired
    private MockPaymentGateway gateway;

    private String customer;
    private long eventId;
    private List<Long> seats;

    @BeforeEach
    void setUpEvent() throws Exception {
        String organizer = tokenFor(Role.ORGANIZER, "org@example.com");
        customer = tokenFor(Role.CUSTOMER, "buyer@example.com");
        eventId = publishedEventWithSeats(organizer, "Rock Night");
        seats = seatIdsOf(eventId);
    }

    @AfterEach
    void resetGateway() {
        gateway.reset();
    }

    @Test
    @DisplayName("an overdue booking expires and its seats become available again")
    void expireOverdueBookings_releasesSeats() throws Exception {
        long bookingId = hold(customer, eventId, seats.subList(0, 2));
        db.update(EXPIRE_BOOKING_SQL, bookingId);

        assertThat(expiryService.expireOverdueBookings()).isEqualTo(1);

        assertThat(db.queryForObject("SELECT status FROM bookings WHERE id = ?", String.class, bookingId))
                .isEqualTo("EXPIRED");
        assertThat(count("SELECT COUNT(*) FROM event_seats WHERE status = 'AVAILABLE'")).isEqualTo(10);
        assertThat(count("SELECT COUNT(*) FROM event_seats WHERE booking_id IS NOT NULL")).isZero();
    }

    @Test
    @DisplayName("a booking that is still within its hold is left alone")
    void expireOverdueBookings_ignoresActiveBookings() throws Exception {
        long bookingId = hold(customer, eventId, seats.subList(0, 2));

        assertThat(expiryService.expireOverdueBookings()).isZero();

        assertThat(db.queryForObject("SELECT status FROM bookings WHERE id = ?", String.class, bookingId))
                .isEqualTo("PENDING");
        assertThat(count("SELECT COUNT(*) FROM event_seats WHERE status = 'HELD'")).isEqualTo(2);
    }

    @Test
    @DisplayName("an expired hold can be taken over, and the old booking's expiry cannot steal the seat back")
    void expiredHold_canBeTakenOver_withoutOldBookingReleasingIt() throws Exception {
        long seatId = seats.get(0);
        long aliceBooking = hold(customer, eventId, List.of(seatId));
        db.update(EXPIRE_BOOKING_SQL, aliceBooking);
        db.update(EXPIRE_SEATS_SQL, aliceBooking);

        // Lazy expiry: Bob can take the seat before the cleanup job has even run.
        String bob = tokenFor(Role.CUSTOMER, "bob@example.com");
        long bobBooking = hold(bob, eventId, List.of(seatId));

        assertThat(expiryService.expireOverdueBookings()).isEqualTo(1);

        assertThat(db.queryForObject("SELECT status FROM bookings WHERE id = ?", String.class, aliceBooking))
                .isEqualTo("EXPIRED");
        assertThat(db.queryForObject("SELECT status FROM event_seats WHERE id = ?", String.class, seatId))
                .isEqualTo("HELD");
        assertThat(db.queryForObject("SELECT booking_id FROM event_seats WHERE id = ?", Long.class, seatId))
                .isEqualTo(bobBooking);
    }

    @Test
    @DisplayName("paying after the hold has expired is rejected and nothing is charged")
    void pay_onExpiredHold_returns422() throws Exception {
        long bookingId = hold(customer, eventId, seats.subList(0, 1));
        db.update(EXPIRE_BOOKING_SQL, bookingId);

        pay(customer, bookingId, "key-0001", "tok_success").andExpect(status().is(422));

        assertThat(count("SELECT COUNT(*) FROM payments")).isZero();
    }

    @Test
    @DisplayName("if the hold expires while the provider is charging, the payment is refunded")
    void holdExpiringDuringPayment_isRefunded() throws Exception {
        long bookingId = hold(customer, eventId, seats.subList(0, 2));
        gateway.setBeforeChargeHook(() -> db.update(EXPIRE_BOOKING_SQL, bookingId));

        pay(customer, bookingId, "key-0001", "tok_success")
                .andExpect(status().is(422))
                .andExpect(jsonPath("$.detail").value(containsString("refunded")));

        assertThat(gateway.refundedReferences()).hasSize(1);
        assertThat(db.queryForObject("SELECT status FROM payments WHERE booking_id = ?", String.class, bookingId))
                .isEqualTo("REFUNDED");
        assertThat(db.queryForObject("SELECT status FROM bookings WHERE id = ?", String.class, bookingId))
                .isEqualTo("PENDING");
        assertThat(count("SELECT COUNT(*) FROM event_seats WHERE status = 'SOLD'")).isZero();
    }
}