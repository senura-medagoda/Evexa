package com.evexa.controller;

import com.evexa.AbstractBookingIT;
import com.evexa.model.enums.Role;
import com.evexa.service.BookingExpiryService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class BookingExpiryIT extends AbstractBookingIT {

    @Autowired
    private BookingExpiryService expiryService;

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

    @Test
    @DisplayName("an overdue booking expires and its seats become available again")
    void expireOverdueBookings_releasesSeats() throws Exception {
        long bookingId = hold(customer, eventId, seats.subList(0, 2));
        db.update(EXPIRE_BOOKING_SQL, bookingId);

        assertThat(expiryService.expireOverdueBookings()).isEqualTo(1);

        assertThat(bookingStatus(bookingId)).isEqualTo("EXPIRED");
        assertThat(count("SELECT COUNT(*) FROM event_seats WHERE status = 'AVAILABLE'")).isEqualTo(10);
        assertThat(count("SELECT COUNT(*) FROM event_seats WHERE booking_id IS NOT NULL")).isZero();
    }

    @Test
    @DisplayName("a booking that is still within its hold is left alone")
    void expireOverdueBookings_ignoresActiveBookings() throws Exception {
        long bookingId = hold(customer, eventId, seats.subList(0, 2));

        assertThat(expiryService.expireOverdueBookings()).isZero();

        assertThat(bookingStatus(bookingId)).isEqualTo("PENDING");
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

        assertThat(bookingStatus(aliceBooking)).isEqualTo("EXPIRED");
        assertThat(db.queryForObject("SELECT status FROM event_seats WHERE id = ?", String.class, seatId))
                .isEqualTo("HELD");
        assertThat(db.queryForObject("SELECT booking_id FROM event_seats WHERE id = ?", Long.class, seatId))
                .isEqualTo(bobBooking);
    }

    @Test
    @DisplayName("checkout on an expired hold is rejected and no payment row is created")
    void checkout_onExpiredHold_returns422() throws Exception {
        long bookingId = hold(customer, eventId, seats.subList(0, 1));
        db.update(EXPIRE_BOOKING_SQL, bookingId);
        db.update(EXPIRE_SEATS_SQL, bookingId);

        checkout(customer, bookingId).andExpect(status().isUnprocessableEntity());

        assertThat(count("SELECT COUNT(*) FROM payments")).isZero();
    }
}