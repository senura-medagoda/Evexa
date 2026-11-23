package com.evexa.service;

import com.evexa.model.Booking;
import com.evexa.model.enums.BookingStatus;
import com.evexa.repository.BookingRepository;
import com.evexa.repository.EventSeatRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.Instant;
import java.util.List;

/**
 * Releases the seats of unpaid bookings whose hold has run out. Each booking is handled in its own
 * short transaction, so one problem never blocks the rest, and locks are held only briefly.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class BookingExpiryService {

    private static final int BATCH_SIZE = 200;

    private final BookingRepository bookingRepository;
    private final EventSeatRepository eventSeatRepository;
    private final TransactionTemplate transactionTemplate;
    private final Clock clock;

    /** Returns how many bookings were expired in this run. */
    public int expireOverdueBookings() {
        Instant now = Instant.now(clock);
        List<Long> overdueIds = bookingRepository.findIdsExpiredBefore(
                BookingStatus.PENDING, now, PageRequest.of(0, BATCH_SIZE));

        int expired = 0;
        for (Long bookingId : overdueIds) {
            try {
                Boolean done = transactionTemplate.execute(status -> expireIfStillOverdue(bookingId, now));
                if (Boolean.TRUE.equals(done)) {
                    expired++;
                }
            } catch (RuntimeException ex) {
                log.warn("Could not expire booking {}; it will be retried on the next run", bookingId, ex);
            }
        }
        if (expired > 0) {
            log.info("Expired {} unpaid booking(s)", expired);
        }
        return expired;
    }

    private boolean expireIfStillOverdue(Long bookingId, Instant now) {
        // Lock the booking first, then re-check: a payment may have confirmed it a moment ago.
        Booking booking = bookingRepository.findByIdForUpdate(bookingId).orElse(null);
        if (booking == null
                || booking.getStatus() != BookingStatus.PENDING
                || booking.getExpiresAt().isAfter(now)) {
            return false;
        }
        eventSeatRepository.releaseHeldSeats(bookingId, now);
        booking.setStatus(BookingStatus.EXPIRED);
        return true;
    }
}