package com.evexa.service;

import com.evexa.config.BookingProperties;
import com.evexa.dto.request.HoldSeatsRequest;
import com.evexa.dto.response.BookingResponse;
import com.evexa.dto.response.BookingSummaryResponse;
import com.evexa.dto.response.PageResponse;
import com.evexa.exception.BusinessRuleException;
import com.evexa.exception.ResourceNotFoundException;
import com.evexa.exception.SeatUnavailableException;
import com.evexa.mapper.BookingMapper;
import com.evexa.model.Booking;
import com.evexa.model.BookingItem;
import com.evexa.model.Event;
import com.evexa.model.EventSeat;
import com.evexa.model.enums.BookingStatus;
import com.evexa.model.enums.EventStatus;
import com.evexa.repository.BookingItemRepository;
import com.evexa.repository.BookingRepository;
import com.evexa.repository.EventRepository;
import com.evexa.repository.EventSeatRepository;
import com.evexa.util.PageableUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * The customer's side of booking: hold seats, look at bookings, release a hold.
 * Field order matters: the unit test builds this class with an explicit constructor.
 */
@Service
@RequiredArgsConstructor
public class BookingService {

    private static final Set<String> SORTABLE = Set.of("createdAt", "expiresAt");

    private final EventRepository eventRepository;
    private final EventSeatRepository eventSeatRepository;
    private final BookingRepository bookingRepository;
    private final BookingItemRepository bookingItemRepository;
    private final BookingMapper bookingMapper;
    private final BookingProperties properties;
    private final Clock clock;

    /**
     * Holds seats for a customer. The whole method is ONE transaction: the seat rows are locked
     * ("SELECT ... FOR UPDATE"), checked and updated before anyone else can read them, so two
     * buyers can never both get the same seat.
     */
    @Transactional
    public BookingResponse holdSeats(Long customerId, HoldSeatsRequest request) {
        Instant now = Instant.now(clock);

        // Sorted ids: every transaction locks seats in the same order, so deadlocks cannot happen.
        List<Long> seatIds = request.seatIds().stream().distinct().sorted().toList();
        if (seatIds.size() > properties.maxSeatsPerBooking()) {
            throw new BusinessRuleException(
                    "You can book at most " + properties.maxSeatsPerBooking() + " seats at a time.");
        }

        Event event = eventRepository.findByIdAndStatus(request.eventId(), EventStatus.PUBLISHED)
                .orElseThrow(() -> new ResourceNotFoundException("Event not found with id " + request.eventId()));
        if (!event.getStartTime().isAfter(now)) {
            throw new BusinessRuleException("This event has already started.");
        }
        if (bookingRepository.countByCustomerIdAndStatus(customerId, BookingStatus.PENDING)
                >= properties.maxActiveHolds()) {
            throw new BusinessRuleException("You already have " + properties.maxActiveHolds()
                    + " unpaid bookings. Pay for or release one first.");
        }

        List<EventSeat> seats = eventSeatRepository.lockSeats(event.getId(), seatIds);
        if (seats.size() != seatIds.size()) {
            throw new ResourceNotFoundException("One or more seats do not belong to this event.");
        }
        List<Long> unavailable = seats.stream()
                .filter(seat -> !seat.isAvailableAt(now))
                .map(EventSeat::getId)
                .toList();
        if (!unavailable.isEmpty()) {
            throw new SeatUnavailableException(unavailable);
        }

        Instant expiresAt = now.plus(properties.holdDuration());
        BigDecimal total = seats.stream().map(EventSeat::getPrice).reduce(BigDecimal.ZERO, BigDecimal::add);
        Booking booking = bookingRepository.save(Booking.builder()
                .customerId(customerId)
                .event(event)
                .status(BookingStatus.PENDING)
                .totalAmount(total)
                .expiresAt(expiresAt)
                .build());

        List<BookingItem> items = new ArrayList<>(seats.size());
        for (EventSeat seat : seats) {
            seat.hold(booking.getId(), expiresAt);
            items.add(BookingItem.builder()
                    .bookingId(booking.getId())
                    .eventSeatId(seat.getId())
                    .sectionName(seat.getSectionName())
                    .rowLabel(seat.getRowLabel())
                    .seatNumber(seat.getSeatNumber())
                    .categoryName(seat.getCategoryName())
                    .price(seat.getPrice())
                    .build());
        }
        bookingItemRepository.saveAll(items);
        return bookingMapper.toResponse(booking, items);
    }

    @Transactional(readOnly = true)
    public PageResponse<BookingSummaryResponse> list(Long customerId, BookingStatus status, Pageable pageable) {
        PageableUtils.requireSortableBy(pageable, SORTABLE);
        Page<Booking> page = (status == null)
                ? bookingRepository.findByCustomerId(customerId, pageable)
                : bookingRepository.findByCustomerIdAndStatus(customerId, status, pageable);
        return PageResponse.from(page.map(bookingMapper::toSummary));
    }

    @Transactional(readOnly = true)
    public BookingResponse get(Long customerId, Long bookingId) {
        Booking booking = bookingRepository.findByIdAndCustomerId(bookingId, customerId)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found with id " + bookingId));
        return bookingMapper.toResponse(booking, bookingItemRepository.findByBookingIdOrderByIdAsc(bookingId));
    }

    /** The customer gives up an unpaid hold; the seats become available again immediately. */
    @Transactional
    public void releaseHold(Long customerId, Long bookingId) {
        Booking booking = bookingRepository.findOwnedForUpdate(bookingId, customerId)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found with id " + bookingId));
        if (booking.getStatus() != BookingStatus.PENDING) {
            throw new BusinessRuleException("Only unpaid bookings can be released.");
        }
        eventSeatRepository.releaseHeldSeats(bookingId, Instant.now(clock));
        booking.setStatus(BookingStatus.CANCELLED);
    }
}