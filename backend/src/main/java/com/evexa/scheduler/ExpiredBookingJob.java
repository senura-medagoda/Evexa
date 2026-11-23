package com.evexa.scheduler;

import com.evexa.service.BookingExpiryService;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Frees the seats of unpaid bookings whose hold has run out. "fixedDelay" waits for one run to
 * finish before counting the interval, so runs can never overlap inside one application instance.
 */
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "evexa.scheduling.enabled", havingValue = "true", matchIfMissing = true)
public class ExpiredBookingJob {

    private final BookingExpiryService expiryService;

    @Scheduled(fixedDelayString = "${evexa.booking.expiry-scan-interval:PT30S}")
    public void run() {
        expiryService.expireOverdueBookings();
    }
}