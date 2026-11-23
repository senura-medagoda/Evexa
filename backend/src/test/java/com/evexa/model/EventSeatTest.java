package com.evexa.model;

import com.evexa.TestFixtures;
import com.evexa.model.enums.SeatStatus;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class EventSeatTest {

    private static final Instant NOW = Instant.parse("2026-12-01T10:00:00Z");

    @Test
    @DisplayName("an available seat can be bought")
    void availableSeat_isAvailable() {
        EventSeat seat = TestFixtures.seat(1, SeatStatus.AVAILABLE, null);

        assertThat(seat.isAvailableAt(NOW)).isTrue();
        assertThat(seat.effectiveStatusAt(NOW)).isEqualTo(SeatStatus.AVAILABLE);
    }

    @Test
    @DisplayName("a seat held by someone else is not available while the hold lasts")
    void activeHold_isNotAvailable() {
        EventSeat seat = TestFixtures.seat(1, SeatStatus.HELD, NOW.plus(Duration.ofMinutes(5)));

        assertThat(seat.isAvailableAt(NOW)).isFalse();
        assertThat(seat.effectiveStatusAt(NOW)).isEqualTo(SeatStatus.HELD);
    }

    @Test
    @DisplayName("a hold whose time has run out counts as available (lazy expiry)")
    void expiredHold_isAvailable() {
        EventSeat seat = TestFixtures.seat(1, SeatStatus.HELD, NOW.minus(Duration.ofMinutes(1)));

        assertThat(seat.isAvailableAt(NOW)).isTrue();
        assertThat(seat.effectiveStatusAt(NOW)).isEqualTo(SeatStatus.AVAILABLE);
    }

    @Test
    @DisplayName("a hold that expires exactly now is already available")
    void holdExpiringExactlyNow_isAvailable() {
        EventSeat seat = TestFixtures.seat(1, SeatStatus.HELD, NOW);

        assertThat(seat.isAvailableAt(NOW)).isTrue();
    }

    @Test
    @DisplayName("a sold seat is never available")
    void soldSeat_isNeverAvailable() {
        EventSeat seat = TestFixtures.seat(1, SeatStatus.SOLD, null);

        assertThat(seat.isAvailableAt(NOW)).isFalse();
        assertThat(seat.effectiveStatusAt(NOW)).isEqualTo(SeatStatus.SOLD);
    }

    @Test
    @DisplayName("hold() records the booking and the expiry")
    void hold_setsStatusBookingAndExpiry() {
        EventSeat seat = TestFixtures.seat(1, SeatStatus.AVAILABLE, null);
        Instant until = NOW.plus(Duration.ofMinutes(10));

        seat.hold(55L, until);

        assertThat(seat.getStatus()).isEqualTo(SeatStatus.HELD);
        assertThat(seat.getBookingId()).isEqualTo(55L);
        assertThat(seat.getHeldUntil()).isEqualTo(until);
    }
}