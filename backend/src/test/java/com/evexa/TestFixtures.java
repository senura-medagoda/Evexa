package com.evexa;

import com.evexa.model.EventSeat;
import com.evexa.model.enums.SeatStatus;
import org.springframework.beans.BeanUtils;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.Instant;

/** Builders for entities that production code never constructs directly. */
public final class TestFixtures {

    private TestFixtures() {
    }

    public static EventSeat seat(long id, SeatStatus status, Instant heldUntil) {
        EventSeat seat = BeanUtils.instantiateClass(EventSeat.class);
        ReflectionTestUtils.setField(seat, "id", id);
        ReflectionTestUtils.setField(seat, "eventId", 1L);
        ReflectionTestUtils.setField(seat, "sectionName", "Main");
        ReflectionTestUtils.setField(seat, "rowLabel", "A");
        ReflectionTestUtils.setField(seat, "seatNumber", (int) id);
        ReflectionTestUtils.setField(seat, "categoryName", "Standard");
        ReflectionTestUtils.setField(seat, "price", new BigDecimal("5000.00"));
        ReflectionTestUtils.setField(seat, "status", status);
        ReflectionTestUtils.setField(seat, "heldUntil", heldUntil);
        return seat;
    }
}