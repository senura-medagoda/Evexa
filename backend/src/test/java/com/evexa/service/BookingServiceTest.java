package com.evexa.service;

import com.evexa.TestFixtures;
import com.evexa.config.BookingProperties;
import com.evexa.dto.request.HoldSeatsRequest;
import com.evexa.exception.BusinessRuleException;
import com.evexa.exception.ResourceNotFoundException;
import com.evexa.exception.SeatUnavailableException;
import com.evexa.mapper.BookingMapper;
import com.evexa.model.Booking;
import com.evexa.model.Event;
import com.evexa.model.EventSeat;
import com.evexa.model.enums.BookingStatus;
import com.evexa.model.enums.EventCategory;
import com.evexa.model.enums.EventStatus;
import com.evexa.model.enums.SeatStatus;
import com.evexa.repository.BookingItemRepository;
import com.evexa.repository.BookingRepository;
import com.evexa.repository.EventRepository;
import com.evexa.repository.EventSeatRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BookingServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-01T10:00:00Z");
    private static final long CUSTOMER_ID = 5L;
    private static final long EVENT_ID = 1L;

    @Mock
    private EventRepository eventRepository;
    @Mock
    private EventSeatRepository eventSeatRepository;
    @Mock
    private BookingRepository bookingRepository;
    @Mock
    private BookingItemRepository bookingItemRepository;
    @Mock
    private BookingMapper bookingMapper;

    private BookingService bookingService;

    @BeforeEach
    void setUp() {
        // Test limits: at most 3 seats per booking and 2 unpaid bookings per customer.
        BookingProperties properties = new BookingProperties(Duration.ofMinutes(10), 3, 2);
        bookingService = new BookingService(eventRepository, eventSeatRepository, bookingRepository,
                bookingItemRepository, bookingMapper, properties, Clock.fixed(NOW, ZoneOffset.UTC));
    }

    private static Event publishedEvent(Instant start) {
        Event event = Event.builder()
                .title("Night")
                .category(EventCategory.CONCERT)
                .status(EventStatus.PUBLISHED)
                .startTime(start)
                .endTime(start.plus(Duration.ofHours(3)))
                .build();
        ReflectionTestUtils.setField(event, "id", EVENT_ID);
        return event;
    }

    private void givenPublishedEvent() {
        when(eventRepository.findByIdAndStatus(EVENT_ID, EventStatus.PUBLISHED))
                .thenReturn(Optional.of(publishedEvent(NOW.plus(Duration.ofDays(10)))));
    }

    private void givenOpenBookings(long open) {
        when(bookingRepository.countByCustomerIdAndStatus(CUSTOMER_ID, BookingStatus.PENDING)).thenReturn(open);
    }

    @Test
    @DisplayName("holding more seats than the limit is rejected before any database work")
    void hold_tooManySeats_isRejected() {
        HoldSeatsRequest request = new HoldSeatsRequest(EVENT_ID, List.of(1L, 2L, 3L, 4L));

        assertThatThrownBy(() -> bookingService.holdSeats(CUSTOMER_ID, request))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("at most 3");
    }

    @Test
    @DisplayName("an event that is not published cannot be booked")
    void hold_unpublishedEvent_isNotFound() {
        when(eventRepository.findByIdAndStatus(EVENT_ID, EventStatus.PUBLISHED)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> bookingService.holdSeats(CUSTOMER_ID, new HoldSeatsRequest(EVENT_ID, List.of(1L))))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    @DisplayName("an event that has already started cannot be booked")
    void hold_startedEvent_isRejected() {
        when(eventRepository.findByIdAndStatus(EVENT_ID, EventStatus.PUBLISHED))
                .thenReturn(Optional.of(publishedEvent(NOW.minus(Duration.ofHours(1)))));

        assertThatThrownBy(() -> bookingService.holdSeats(CUSTOMER_ID, new HoldSeatsRequest(EVENT_ID, List.of(1L))))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("already started");
    }

    @Test
    @DisplayName("a customer with too many unpaid bookings cannot hold more seats")
    void hold_tooManyOpenBookings_isRejected() {
        givenPublishedEvent();
        givenOpenBookings(2L);

        assertThatThrownBy(() -> bookingService.holdSeats(CUSTOMER_ID, new HoldSeatsRequest(EVENT_ID, List.of(1L))))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("unpaid");
    }

    @Test
    @DisplayName("seat ids that do not belong to the event are rejected")
    void hold_unknownSeat_isNotFound() {
        givenPublishedEvent();
        givenOpenBookings(0L);
        when(eventSeatRepository.lockSeats(EVENT_ID, List.of(1L, 2L)))
                .thenReturn(List.of(TestFixtures.seat(1, SeatStatus.AVAILABLE, null)));

        assertThatThrownBy(() -> bookingService.holdSeats(CUSTOMER_ID, new HoldSeatsRequest(EVENT_ID, List.of(1L, 2L))))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    @DisplayName("a seat held by someone else is reported as unavailable, with its id")
    void hold_seatHeldBySomeoneElse_isRejectedWithSeatIds() {
        givenPublishedEvent();
        givenOpenBookings(0L);
        when(eventSeatRepository.lockSeats(EVENT_ID, List.of(1L, 2L))).thenReturn(List.of(
                TestFixtures.seat(1, SeatStatus.AVAILABLE, null),
                TestFixtures.seat(2, SeatStatus.HELD, NOW.plus(Duration.ofMinutes(5)))));

        assertThatThrownBy(() -> bookingService.holdSeats(CUSTOMER_ID, new HoldSeatsRequest(EVENT_ID, List.of(2L, 1L))))
                .isInstanceOfSatisfying(SeatUnavailableException.class,
                        ex -> assertThat(ex.getSeatIds()).containsExactly(2L));
    }

    @Test
    @DisplayName("holding free seats, including a seat whose old hold expired, creates a booking")
    void hold_success_holdsSeatsAndTotalsThePrice() {
        givenPublishedEvent();
        givenOpenBookings(0L);
        EventSeat free = TestFixtures.seat(1, SeatStatus.AVAILABLE, null);
        EventSeat expiredHold = TestFixtures.seat(2, SeatStatus.HELD, NOW.minus(Duration.ofMinutes(1)));
        when(eventSeatRepository.lockSeats(EVENT_ID, List.of(1L, 2L))).thenReturn(List.of(free, expiredHold));
        when(bookingRepository.save(any(Booking.class))).thenAnswer(invocation -> {
            Booking booking = invocation.getArgument(0);
            ReflectionTestUtils.setField(booking, "id", 55L);
            return booking;
        });

        bookingService.holdSeats(CUSTOMER_ID, new HoldSeatsRequest(EVENT_ID, List.of(1L, 2L)));

        ArgumentCaptor<Booking> captor = ArgumentCaptor.forClass(Booking.class);
        verify(bookingRepository).save(captor.capture());
        Booking saved = captor.getValue();
        Instant expectedExpiry = NOW.plus(Duration.ofMinutes(10));

        assertThat(saved.getStatus()).isEqualTo(BookingStatus.PENDING);
        assertThat(saved.getCustomerId()).isEqualTo(CUSTOMER_ID);
        assertThat(saved.getTotalAmount()).isEqualByComparingTo("10000.00");
        assertThat(saved.getExpiresAt()).isEqualTo(expectedExpiry);

        assertThat(free.getStatus()).isEqualTo(SeatStatus.HELD);
        assertThat(free.getBookingId()).isEqualTo(55L);
        assertThat(free.getHeldUntil()).isEqualTo(expectedExpiry);
        assertThat(expiredHold.getStatus()).isEqualTo(SeatStatus.HELD);
        assertThat(expiredHold.getBookingId()).isEqualTo(55L);
        assertThat(expiredHold.getHeldUntil()).isEqualTo(expectedExpiry);

        verify(bookingItemRepository).saveAll(anyList());
    }
}