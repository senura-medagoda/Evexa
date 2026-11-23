package com.evexa.service;

import com.evexa.dto.request.EventRequest;
import com.evexa.dto.request.TicketCategoryRequest;
import com.evexa.exception.BusinessRuleException;
import com.evexa.mapper.EventMapper;
import com.evexa.mapper.TicketCategoryMapper;
import com.evexa.model.Event;
import com.evexa.model.Venue;
import com.evexa.model.enums.BookingStatus;
import com.evexa.model.enums.EventCategory;
import com.evexa.model.enums.EventStatus;
import com.evexa.repository.BookingRepository;
import com.evexa.repository.EventRepository;
import com.evexa.repository.EventSeatRepository;
import com.evexa.repository.TicketCategoryRepository;
import com.evexa.repository.UserRepository;
import com.evexa.repository.VenueRepository;
import com.evexa.repository.VenueSectionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EventServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-01T00:00:00Z");
    private static final long ORGANIZER_ID = 7L;
    private static final long EVENT_ID = 1L;
    private static final long VENUE_ID = 10L;

    @Mock
    private EventRepository eventRepository;
    @Mock
    private VenueRepository venueRepository;
    @Mock
    private VenueSectionRepository sectionRepository;
    @Mock
    private TicketCategoryRepository categoryRepository;
    @Mock
    private EventSeatRepository eventSeatRepository;
    @Mock
    private BookingRepository bookingRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private EventMapper eventMapper;
    @Mock
    private TicketCategoryMapper categoryMapper;

    private EventService eventService;

    @BeforeEach
    void setUp() {
        Clock frozenClock = Clock.fixed(NOW, ZoneOffset.UTC);
        eventService = new EventService(eventRepository, venueRepository, sectionRepository,
                categoryRepository, eventSeatRepository, bookingRepository, userRepository,
                eventMapper, categoryMapper, frozenClock);
    }

    private static Event event(EventStatus status, Instant start) {
        Venue venue = Venue.builder().name("Hall").address("1 Road").city("Colombo").build();
        ReflectionTestUtils.setField(venue, "id", VENUE_ID);
        Event event = Event.builder()
                .venue(venue)
                .title("Night")
                .category(EventCategory.CONCERT)
                .status(status)
                .startTime(start)
                .endTime(start.plus(Duration.ofHours(3)))
                .build();
        ReflectionTestUtils.setField(event, "id", EVENT_ID);
        return event;
    }

    private void givenOwnedEvent(Event event) {
        when(eventRepository.findByIdAndOrganizerId(EVENT_ID, ORGANIZER_ID)).thenReturn(Optional.of(event));
    }

    // ---------- publish ----------

    @Test
    @DisplayName("publishing an event without ticket categories is rejected")
    void publish_withoutCategories_isRejected() {
        givenOwnedEvent(event(EventStatus.DRAFT, NOW.plus(Duration.ofDays(10))));
        when(categoryRepository.countByEventId(EVENT_ID)).thenReturn(0L);

        assertThatThrownBy(() -> eventService.publish(ORGANIZER_ID, EVENT_ID))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("ticket category");
    }

    @Test
    @DisplayName("publishing an event whose start time has passed is rejected")
    void publish_pastStart_isRejected() {
        givenOwnedEvent(event(EventStatus.DRAFT, NOW.minus(Duration.ofDays(1))));

        assertThatThrownBy(() -> eventService.publish(ORGANIZER_ID, EVENT_ID))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("future");
    }

    @Test
    @DisplayName("publishing marks the event published and generates its seats")
    void publish_generatesEventSeats() {
        Event event = event(EventStatus.DRAFT, NOW.plus(Duration.ofDays(10)));
        givenOwnedEvent(event);
        when(categoryRepository.countByEventId(EVENT_ID)).thenReturn(2L);

        eventService.publish(ORGANIZER_ID, EVENT_ID);

        assertThat(event.getStatus()).isEqualTo(EventStatus.PUBLISHED);
        verify(eventSeatRepository).generateForEvent(EVENT_ID, NOW);
    }

    // ---------- update / create ----------

    @Test
    @DisplayName("an already published event cannot be edited")
    void update_publishedEvent_isRejected() {
        givenOwnedEvent(event(EventStatus.PUBLISHED, NOW.plus(Duration.ofDays(10))));
        EventRequest request = new EventRequest("New title", null, EventCategory.CONCERT, VENUE_ID,
                NOW.plus(Duration.ofDays(11)), NOW.plus(Duration.ofDays(12)), null);

        assertThatThrownBy(() -> eventService.update(ORGANIZER_ID, EVENT_ID, request))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("draft");
    }

    @Test
    @DisplayName("creating an event that ends before it starts is rejected")
    void create_endBeforeStart_isRejected() {
        Instant start = NOW.plus(Duration.ofDays(10));
        EventRequest request = new EventRequest("Night", null, EventCategory.CONCERT, VENUE_ID,
                start, start.minus(Duration.ofHours(1)), null);

        assertThatThrownBy(() -> eventService.create(ORGANIZER_ID, request))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("end time");
    }

    // ---------- cancel ----------

    @Test
    @DisplayName("a cancelled event cannot be cancelled again")
    void cancel_alreadyCancelled_isRejected() {
        givenOwnedEvent(event(EventStatus.CANCELLED, NOW.plus(Duration.ofDays(10))));

        assertThatThrownBy(() -> eventService.cancel(ORGANIZER_ID, EVENT_ID))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("already cancelled");
    }

    @Test
    @DisplayName("an event with unpaid or confirmed bookings cannot be cancelled")
    void cancel_withActiveBookings_isRejected() {
        Event event = event(EventStatus.PUBLISHED, NOW.plus(Duration.ofDays(10)));
        givenOwnedEvent(event);
        when(bookingRepository.existsByEventIdAndStatusIn(EVENT_ID,
                List.of(BookingStatus.PENDING, BookingStatus.CONFIRMED))).thenReturn(true);

        assertThatThrownBy(() -> eventService.cancel(ORGANIZER_ID, EVENT_ID))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("bookings");
        assertThat(event.getStatus()).isEqualTo(EventStatus.PUBLISHED);
    }

    // ---------- unpublish ----------

    @Test
    @DisplayName("only published events can be unpublished")
    void unpublish_draftEvent_isRejected() {
        givenOwnedEvent(event(EventStatus.DRAFT, NOW.plus(Duration.ofDays(10))));

        assertThatThrownBy(() -> eventService.unpublish(ORGANIZER_ID, EVENT_ID))
                .isInstanceOf(BusinessRuleException.class);
    }

    @Test
    @DisplayName("an event that already has bookings cannot be unpublished and keeps its seats")
    void unpublish_withBookings_isRejected() {
        givenOwnedEvent(event(EventStatus.PUBLISHED, NOW.plus(Duration.ofDays(10))));
        when(bookingRepository.existsByEventId(EVENT_ID)).thenReturn(true);

        assertThatThrownBy(() -> eventService.unpublish(ORGANIZER_ID, EVENT_ID))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("bookings");
        verify(eventSeatRepository, never()).deleteAllForEvent(anyLong());
    }

    @Test
    @DisplayName("unpublishing an event without bookings deletes its seats and returns it to draft")
    void unpublish_withoutBookings_deletesSeats() {
        Event event = event(EventStatus.PUBLISHED, NOW.plus(Duration.ofDays(10)));
        givenOwnedEvent(event);
        when(bookingRepository.existsByEventId(EVENT_ID)).thenReturn(false);

        eventService.unpublish(ORGANIZER_ID, EVENT_ID);

        assertThat(event.getStatus()).isEqualTo(EventStatus.DRAFT);
        verify(eventSeatRepository).deleteAllForEvent(EVENT_ID);
    }

    // ---------- categories ----------

    @Test
    @DisplayName("a category cannot use a section from another venue")
    void addCategory_sectionOfOtherVenue_isRejected() {
        givenOwnedEvent(event(EventStatus.DRAFT, NOW.plus(Duration.ofDays(10))));
        when(sectionRepository.findByIdAndVenueId(99L, VENUE_ID)).thenReturn(Optional.empty());
        TicketCategoryRequest request = new TicketCategoryRequest("VIP", 99L, new BigDecimal("1000.00"));

        assertThatThrownBy(() -> eventService.addCategory(ORGANIZER_ID, EVENT_ID, request))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("venue");
    }
}