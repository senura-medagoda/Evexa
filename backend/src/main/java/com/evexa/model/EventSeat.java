package com.evexa.model;

import com.evexa.model.enums.SeatStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * One sellable chair of one event. Rows are created in bulk by SQL when an event is published,
 * so this class has no builder. Its only state changes are the methods below.
 */
@Entity
@Table(name = "event_seats")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class EventSeat extends BaseEntity {

    @Column(name = "event_id", nullable = false, updatable = false)
    private Long eventId;

    @Column(name = "venue_seat_id", nullable = false, updatable = false)
    private Long venueSeatId;

    @Column(name = "ticket_category_id", nullable = false, updatable = false)
    private Long ticketCategoryId;

    @Column(name = "section_name", nullable = false, updatable = false, length = 100)
    private String sectionName;

    @Column(name = "row_label", nullable = false, updatable = false, length = 5)
    private String rowLabel;

    @Column(name = "seat_number", nullable = false, updatable = false)
    private int seatNumber;

    @Column(name = "category_name", nullable = false, updatable = false, length = 100)
    private String categoryName;

    @Column(name = "price", nullable = false, updatable = false, precision = 10, scale = 2)
    private BigDecimal price;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private SeatStatus status;

    @Column(name = "held_until")
    private Instant heldUntil;

    @Column(name = "booking_id")
    private Long bookingId;

    /** Optimistic lock: Hibernate adds "WHERE version = ?" to every update and increments it. */
    @Version
    @Column(name = "version", nullable = false)
    private long version;

    /** The status a buyer should see: a hold whose time has run out counts as AVAILABLE ("lazy expiry"). */
    public SeatStatus effectiveStatusAt(Instant now) {
        if (status == SeatStatus.HELD && heldUntil != null && !heldUntil.isAfter(now)) {
            return SeatStatus.AVAILABLE;
        }
        return status;
    }

    public boolean isAvailableAt(Instant now) {
        return effectiveStatusAt(now) == SeatStatus.AVAILABLE;
    }

    public void hold(Long newBookingId, Instant until) {
        this.status = SeatStatus.HELD;
        this.bookingId = newBookingId;
        this.heldUntil = until;
    }
}