package com.evexa.controller;

import com.evexa.AbstractBookingIT;
import com.evexa.dto.request.HoldSeatsRequest;
import com.evexa.exception.SeatUnavailableException;
import com.evexa.model.User;
import com.evexa.model.enums.Role;
import com.evexa.model.enums.UserStatus;
import com.evexa.service.BookingService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Proves the booking engine under real concurrency. These tests call the service directly from
 * many threads, so every thread runs its own database transaction against the real MySQL.
 */
class SeatHoldConcurrencyIT extends AbstractBookingIT {

    private static final int BUYERS = 200;

    @Autowired
    private BookingService bookingService;

    private long eventId;
    private List<Long> seatIds;

    @BeforeEach
    void setUpEvent() throws Exception {
        String organizer = tokenFor(Role.ORGANIZER, "org@example.com");
        eventId = publishedEventWithSeats(organizer, "Rock Night");
        seatIds = seatIdsOf(eventId);
    }

    @Test
    @DisplayName("200 buyers race for the same seat: exactly one wins")
    void oneSeat_twoHundredBuyers_exactlyOneWins() throws Exception {
        long seatId = seatIds.get(0);
        List<Long> customerIds = createCustomers(BUYERS);

        List<Callable<Boolean>> tasks = new ArrayList<>();
        for (Long customerId : customerIds) {
            tasks.add(() -> tryHold(customerId, List.of(seatId)));
        }
        List<Boolean> results = runAtTheSameTime(tasks);

        long winners = results.stream().filter(Boolean::booleanValue).count();
        assertThat(winners).isEqualTo(1);
        assertThat(results).hasSize(BUYERS);

        assertThat(count("SELECT COUNT(*) FROM bookings")).isEqualTo(1);
        assertThat(count("SELECT COUNT(*) FROM booking_items")).isEqualTo(1);
        assertThat(count("SELECT COUNT(*) FROM event_seats WHERE status = 'HELD'")).isEqualTo(1);
        // Hibernate's optimistic-lock counter moved exactly once: 0 -> 1.
        assertThat(db.queryForObject("SELECT version FROM event_seats WHERE id = ?", Long.class, seatId))
                .isEqualTo(1L);
    }

    @Test
    @DisplayName("100 buyers each grab two random seats of ten: no oversell and no deadlock")
    void overlappingHolds_neverOversellOrDeadlock() throws Exception {
        List<Long> customerIds = createCustomers(100);

        List<Callable<Boolean>> tasks = new ArrayList<>();
        for (Long customerId : customerIds) {
            List<Long> shuffled = new ArrayList<>(seatIds);
            Collections.shuffle(shuffled, ThreadLocalRandom.current());
            List<Long> chosen = new ArrayList<>(shuffled.subList(0, 2));
            tasks.add(() -> tryHold(customerId, chosen));
        }
        // A deadlock or lock failure would surface here as an exception and fail the test.
        List<Boolean> results = runAtTheSameTime(tasks);

        long winners = results.stream().filter(Boolean::booleanValue).count();
        // Ten seats can serve at most five two-seat bookings, and at least the first buyer wins.
        assertThat(winners).isBetween(1L, 5L);

        assertThat(count("SELECT COUNT(*) FROM bookings WHERE status = 'PENDING'")).isEqualTo((int) winners);
        assertThat(count("SELECT COUNT(*) FROM booking_items")).isEqualTo((int) winners * 2);
        assertThat(count("SELECT COUNT(*) FROM event_seats WHERE status = 'HELD'")).isEqualTo((int) winners * 2);
        // No seat appears in two bookings.
        assertThat(count("SELECT COUNT(*) FROM (SELECT event_seat_id FROM booking_items "
                + "GROUP BY event_seat_id HAVING COUNT(*) > 1) duplicated_seats")).isZero();
    }

    // ---------- helpers ----------

    /** Returns true if the hold succeeded, false if the seats were taken. Any other failure propagates. */
    private boolean tryHold(Long customerId, List<Long> seats) {
        try {
            bookingService.holdSeats(customerId, new HoldSeatsRequest(eventId, seats));
            return true;
        } catch (SeatUnavailableException ex) {
            return false;
        }
    }

    private List<Long> createCustomers(int count) {
        String sharedHash = passwordEncoder.encode(PASSWORD);
        List<User> users = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            users.add(User.builder()
                    .fullName("Buyer " + i)
                    .email("buyer" + i + "@example.com")
                    .passwordHash(sharedHash)
                    .role(Role.CUSTOMER)
                    .status(UserStatus.ACTIVE)
                    .build());
        }
        return userRepository.saveAll(users).stream().map(User::getId).toList();
    }

    /** Starts every task on its own thread and releases them all at the same moment. */
    private List<Boolean> runAtTheSameTime(List<Callable<Boolean>> tasks) throws Exception {
        ExecutorService executor = Executors.newFixedThreadPool(tasks.size());
        try {
            CountDownLatch ready = new CountDownLatch(tasks.size());
            CountDownLatch go = new CountDownLatch(1);
            List<Future<Boolean>> futures = new ArrayList<>();
            for (Callable<Boolean> task : tasks) {
                futures.add(executor.submit(() -> {
                    ready.countDown();
                    go.await();
                    return task.call();
                }));
            }
            ready.await();
            go.countDown();

            List<Boolean> results = new ArrayList<>();
            for (Future<Boolean> future : futures) {
                results.add(future.get(90, TimeUnit.SECONDS));
            }
            return results;
        } finally {
            executor.shutdownNow();
        }
    }
}