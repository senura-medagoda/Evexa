package com.evexa.service;

import com.evexa.dto.request.EventRequest;
import com.evexa.dto.request.TicketCategoryRequest;
import com.evexa.dto.request.UpdateTicketCategoryRequest;
import com.evexa.dto.response.EventDetailResponse;
import com.evexa.dto.response.EventSummaryResponse;
import com.evexa.dto.response.PageResponse;
import com.evexa.dto.response.TicketCategoryResponse;
import com.evexa.exception.BusinessRuleException;
import com.evexa.exception.DuplicateResourceException;
import com.evexa.exception.ResourceNotFoundException;
import com.evexa.mapper.EventMapper;
import com.evexa.mapper.TicketCategoryMapper;
import com.evexa.model.Event;
import com.evexa.model.TicketCategory;
import com.evexa.model.Venue;
import com.evexa.model.VenueSection;
import com.evexa.model.enums.BookingStatus;
import com.evexa.model.enums.EventStatus;
import com.evexa.repository.BookingRepository;
import com.evexa.repository.EventRepository;
import com.evexa.repository.EventSeatRepository;
import com.evexa.repository.TicketCategoryRepository;
import com.evexa.repository.UserRepository;
import com.evexa.repository.VenueRepository;
import com.evexa.repository.VenueSectionRepository;
import com.evexa.util.PageableUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Set;

/**
 * The organizer's side of events: create, edit, price, publish. Every lookup is scoped to the
 * calling organizer, so one organizer can never see or change another's data.
 */
@Service
@RequiredArgsConstructor
public class EventService {

    private static final Set<String> SORTABLE = Set.of("startTime", "title", "createdAt");

    // Day 3: bookings in these states block unpublishing and cancelling.
    private static final List<BookingStatus> ACTIVE_BOOKING_STATUSES =
            List.of(BookingStatus.PENDING, BookingStatus.CONFIRMED);

    private final EventRepository eventRepository;
    private final VenueRepository venueRepository;
    private final VenueSectionRepository sectionRepository;
    private final TicketCategoryRepository categoryRepository;
    private final EventSeatRepository eventSeatRepository;   // Day 3
    private final BookingRepository bookingRepository;       // Day 3
    private final UserRepository userRepository;
    private final EventMapper eventMapper;
    private final TicketCategoryMapper categoryMapper;
    private final Clock clock;

    // ---------- events ----------

    @Transactional
    public EventDetailResponse create(Long organizerId, EventRequest request) {
        validateSchedule(request);
        Venue venue = findOwnedVenue(request.venueId(), organizerId);
        Event event = Event.builder()
                .organizer(userRepository.getReferenceById(organizerId))
                .venue(venue)
                .title(request.title().trim())
                .description(blankToNull(request.description()))
                .category(request.category())
                .status(EventStatus.DRAFT)
                .startTime(request.startTime())
                .endTime(request.endTime())
                .posterUrl(blankToNull(request.posterUrl()))
                .build();
        eventRepository.save(event);
        return toDetail(event);
    }

    @Transactional(readOnly = true)
    public PageResponse<EventSummaryResponse> list(Long organizerId, EventStatus status, Pageable pageable) {
        PageableUtils.requireSortableBy(pageable, SORTABLE);
        Page<Event> page = (status == null)
                ? eventRepository.findByOrganizerId(organizerId, pageable)
                : eventRepository.findByOrganizerIdAndStatus(organizerId, status, pageable);
        return PageResponse.from(page.map(eventMapper::toSummary));
    }

    @Transactional(readOnly = true)
    public EventDetailResponse get(Long organizerId, Long eventId) {
        return toDetail(findOwned(eventId, organizerId));
    }

    @Transactional
    public EventDetailResponse update(Long organizerId, Long eventId, EventRequest request) {
        Event event = findOwned(eventId, organizerId);
        requireStatus(event, EventStatus.DRAFT,
                "Only draft events can be edited. Unpublish the event first.");
        validateSchedule(request);

        Venue venue = findOwnedVenue(request.venueId(), organizerId);
        boolean venueChanged = !venue.getId().equals(event.getVenue().getId());
        if (venueChanged && categoryRepository.countByEventId(eventId) > 0) {
            throw new BusinessRuleException("Remove the ticket categories before changing the venue.");
        }

        event.setVenue(venue);
        event.setTitle(request.title().trim());
        event.setDescription(blankToNull(request.description()));
        event.setCategory(request.category());
        event.setStartTime(request.startTime());
        event.setEndTime(request.endTime());
        event.setPosterUrl(blankToNull(request.posterUrl()));
        return toDetail(event);
    }

    @Transactional
    public EventDetailResponse publish(Long organizerId, Long eventId) {
        Event event = findOwned(eventId, organizerId);
        requireStatus(event, EventStatus.DRAFT, "Only draft events can be published.");
        Instant now = Instant.now(clock);
        if (!event.getStartTime().isAfter(now)) {
            throw new BusinessRuleException("The event start time must be in the future.");
        }
        if (categoryRepository.countByEventId(eventId) == 0) {
            throw new BusinessRuleException("Add at least one ticket category before publishing.");
        }
        event.setStatus(EventStatus.PUBLISHED);
        // Day 3: create one sellable seat per chair of every priced section, in a single SQL statement.
        eventSeatRepository.generateForEvent(eventId, now);
        return toDetail(event);
    }

    @Transactional
    public EventDetailResponse unpublish(Long organizerId, Long eventId) {
        Event event = findOwned(eventId, organizerId);
        requireStatus(event, EventStatus.PUBLISHED, "Only published events can be unpublished.");
        // Day 3: once anyone has booked, seats are part of someone's history and must stay.
        if (bookingRepository.existsByEventId(eventId)) {
            throw new BusinessRuleException("This event already has bookings and cannot be unpublished.");
        }
        eventSeatRepository.deleteAllForEvent(eventId);
        event.setStatus(EventStatus.DRAFT);
        return toDetail(event);
    }

    @Transactional
    public EventDetailResponse cancel(Long organizerId, Long eventId) {
        Event event = findOwned(eventId, organizerId);
        if (event.getStatus() == EventStatus.CANCELLED) {
            throw new BusinessRuleException("The event is already cancelled.");
        }
        // Day 3: customers may have paid. Automatic refunds arrive with the cancellation feature.
        if (bookingRepository.existsByEventIdAndStatusIn(eventId, ACTIVE_BOOKING_STATUSES)) {
            throw new BusinessRuleException(
                    "This event has unpaid or confirmed bookings and cannot be cancelled until they are settled.");
        }
        event.setStatus(EventStatus.CANCELLED);
        return toDetail(event);
    }

    // ---------- ticket categories ----------

    @Transactional
    public TicketCategoryResponse addCategory(Long organizerId, Long eventId, TicketCategoryRequest request) {
        Event event = findOwned(eventId, organizerId);
        requireStatus(event, EventStatus.DRAFT, "Ticket categories can only be changed while the event is a draft.");

        VenueSection section = sectionRepository.findByIdAndVenueId(request.sectionId(), event.getVenue().getId())
                .orElseThrow(() -> new BusinessRuleException("The section does not belong to the event's venue."));

        String name = request.name().trim();
        if (categoryRepository.existsByEventIdAndName(eventId, name)) {
            throw new DuplicateResourceException("This event already has a category named '" + name + "'.");
        }
        if (categoryRepository.existsByEventIdAndSectionId(eventId, section.getId())) {
            throw new DuplicateResourceException("This section already has a price category for this event.");
        }

        TicketCategory category = TicketCategory.builder()
                .event(event)
                .section(section)
                .name(name)
                .price(request.price())
                .build();
        try {
            categoryRepository.saveAndFlush(category);
        } catch (DataIntegrityViolationException ex) {
            throw new DuplicateResourceException("This category conflicts with an existing one.");
        }
        return categoryMapper.toResponse(category);
    }

    @Transactional
    public TicketCategoryResponse updateCategory(Long organizerId, Long eventId, Long categoryId,
                                                 UpdateTicketCategoryRequest request) {
        Event event = findOwned(eventId, organizerId);
        requireStatus(event, EventStatus.DRAFT, "Ticket categories can only be changed while the event is a draft.");
        TicketCategory category = findCategory(categoryId, eventId);

        String name = request.name().trim();
        if (categoryRepository.existsByEventIdAndNameAndIdNot(eventId, name, categoryId)) {
            throw new DuplicateResourceException("This event already has a category named '" + name + "'.");
        }
        category.setName(name);
        category.setPrice(request.price());
        return categoryMapper.toResponse(category);
    }

    @Transactional
    public void deleteCategory(Long organizerId, Long eventId, Long categoryId) {
        Event event = findOwned(eventId, organizerId);
        requireStatus(event, EventStatus.DRAFT, "Ticket categories can only be changed while the event is a draft.");
        categoryRepository.delete(findCategory(categoryId, eventId));
    }

    // ---------- helpers ----------

    private Event findOwned(Long eventId, Long organizerId) {
        return eventRepository.findByIdAndOrganizerId(eventId, organizerId)
                .orElseThrow(() -> new ResourceNotFoundException("Event not found with id " + eventId));
    }

    private Venue findOwnedVenue(Long venueId, Long organizerId) {
        return venueRepository.findByIdAndOrganizerId(venueId, organizerId)
                .orElseThrow(() -> new ResourceNotFoundException("Venue not found with id " + venueId));
    }

    private TicketCategory findCategory(Long categoryId, Long eventId) {
        return categoryRepository.findByIdAndEventId(categoryId, eventId)
                .orElseThrow(() -> new ResourceNotFoundException("Ticket category not found with id " + categoryId));
    }

    private static void requireStatus(Event event, EventStatus required, String message) {
        if (event.getStatus() != required) {
            throw new BusinessRuleException(message);
        }
    }

    private static void validateSchedule(EventRequest request) {
        if (!request.endTime().isAfter(request.startTime())) {
            throw new BusinessRuleException("The end time must be after the start time.");
        }
    }

    private EventDetailResponse toDetail(Event event) {
        List<TicketCategory> categories = categoryRepository.findByEventIdOrderByPriceAsc(event.getId());
        return eventMapper.toDetail(event, categoryMapper.toResponses(categories));
    }

    private static String blankToNull(String value) {
        return (value == null || value.isBlank()) ? null : value.trim();
    }
}