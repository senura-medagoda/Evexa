package com.evexa.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/** One seat of a booking, with a snapshot of what the customer bought (label and price at that moment). */
@Entity
@Table(name = "booking_items")
@Getter
@Builder
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class BookingItem extends BaseEntity {

    @Column(name = "booking_id", nullable = false, updatable = false)
    private Long bookingId;

    @Column(name = "event_seat_id", nullable = false, updatable = false)
    private Long eventSeatId;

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
}