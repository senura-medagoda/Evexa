package com.evexa.service;

import com.evexa.config.TicketingProperties;
import com.evexa.dto.response.BookingResponse;
import com.evexa.exception.BusinessRuleException;
import com.evexa.exception.ResourceNotFoundException;
import com.evexa.mapper.BookingMapper;
import com.evexa.model.Booking;
import com.evexa.model.enums.BookingStatus;
import com.evexa.model.enums.PaymentStatus;
import com.evexa.repository.BookingItemRepository;
import com.evexa.repository.BookingRepository;
import com.evexa.repository.EventSeatRepository;
import com.evexa.repository.PaymentRepository;
import com.evexa.repository.TicketRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.List;

/** Cancels bookings: one at a time for a customer, or all at once when an organizer cancels an event. */
@Service
@RequiredArgsConstructor
public class BookingCancellationService {

    private static final List<BookingStatus> OPEN = List.of(BookingStatus.PENDING, BookingStatus.CONFIRMED);

    private final BookingRepository bookingRepository;
    private final BookingItemRepository bookingItemRepository;
    private final EventSeatRepository eventSeatRepository;
    private final TicketRepository ticketRepository;
    private final PaymentRepository paymentRepository;
    private final RefundService refundService;
    private final BookingMapper bookingMapper;
    private final TicketingProperties properties;
    private final Clock clock;

    @Transactional
    public BookingResponse cancelPaidBooking(Long customerId, Long bookingId) {
        Booking booking = bookingRepository.findOwnedForUpdate(bookingId, customerId)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found with id " + bookingId));
        if (booking.getStatus() != BookingStatus.CONFIRMED) {
            throw new BusinessRuleException(
                    "Only paid bookings can be cancelled here. Release an unpaid booking instead.");
        }
        Instant now = Instant.now(clock);
        Instant lastMoment = booking.getEvent().getStartTime().minus(properties.cancellationCutoff());
        if (!now.isBefore(lastMoment)) {
            throw new BusinessRuleException("Bookings can only be cancelled until "
                    + properties.cancellationCutoff().toHours() + " hours before the event starts.");
        }
        cancelConfirmed(booking, now, "Cancelled by the customer.");
        return bookingMapper.toResponse(booking, bookingItemRepository.findByBookingIdOrderByIdAsc(bookingId));
    }

    /**
     * Called by EventService.cancel inside ITS transaction: if anything here fails (for example a
     * ticket was already checked in), the event stays published and nothing is half-cancelled.
     * Bookings are locked in ascending id order, like every other flow.
     */
    @Transactional
    public void cancelAllForEvent(Long eventId) {
        Instant now = Instant.now(clock);
        for (Long bookingId : bookingRepository.findIdsByEventIdAndStatusIn(eventId, OPEN)) {
            Booking booking = bookingRepository.findByIdForUpdate(bookingId).orElseThrow();
            if (booking.getStatus() == BookingStatus.CONFIRMED) {
                cancelConfirmed(booking, now, "The event was cancelled by the organizer.");
            } else if (booking.getStatus() == BookingStatus.PENDING) {
                eventSeatRepository.releaseHeldSeats(bookingId, now);
                booking.setStatus(BookingStatus.CANCELLED);
            }
            // Any other state means it changed since we listed it (expired, released): nothing to do.
        }
    }

    /** The caller holds the booking lock. */
    private void cancelConfirmed(Booking booking, Instant now, String reason) {
        long expected = bookingItemRepository.countByBookingId(booking.getId());
        int cancelled = ticketRepository.cancelActiveForBooking(booking.getId(), now);
        if (cancelled != expected) {
            // Throwing rolls the whole transaction back, including the tickets cancelled just above.
            throw new BusinessRuleException(
                    "Some tickets of booking " + booking.getId() + " were already used, so it cannot be cancelled.");
        }
        eventSeatRepository.releaseSoldSeats(booking.getId(), now);
        booking.setStatus(BookingStatus.CANCELLED);
        paymentRepository.findFirstByBookingIdAndStatus(booking.getId(), PaymentStatus.SUCCEEDED)
                .ifPresent(payment -> refundService.markForRefund(payment, reason));
    }
}