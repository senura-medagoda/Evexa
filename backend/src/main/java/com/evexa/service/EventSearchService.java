package com.evexa.service;

import com.evexa.dto.request.EventSearchCriteria;
import com.evexa.dto.response.EventDetailResponse;
import com.evexa.dto.response.EventSummaryResponse;
import com.evexa.dto.response.PageResponse;
import com.evexa.exception.ResourceNotFoundException;
import com.evexa.mapper.EventMapper;
import com.evexa.mapper.TicketCategoryMapper;
import com.evexa.model.Event;
import com.evexa.model.TicketCategory;
import com.evexa.model.enums.EventStatus;
import com.evexa.repository.EventRepository;
import com.evexa.repository.EventSpecifications;
import com.evexa.repository.TicketCategoryRepository;
import com.evexa.util.PageableUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Set;

/**
 * What anonymous visitors can see: only PUBLISHED events that have not started yet.
 */
@Service
@RequiredArgsConstructor
public class EventSearchService {

    private static final Set<String> SORTABLE = Set.of("startTime", "title", "createdAt");

    private final EventRepository eventRepository;
    private final TicketCategoryRepository categoryRepository;
    private final EventMapper eventMapper;
    private final TicketCategoryMapper categoryMapper;
    private final Clock clock;

    @Transactional(readOnly = true)
    public PageResponse<EventSummaryResponse> search(EventSearchCriteria criteria, Pageable pageable) {
        PageableUtils.requireSortableBy(pageable, SORTABLE);

        Specification<Event> spec = EventSpecifications.publishedAndUpcoming(Instant.now(clock));
        if (StringUtils.hasText(criteria.query())) {
            spec = spec.and(EventSpecifications.titleContains(criteria.query()));
        }
        if (criteria.category() != null) {
            spec = spec.and(EventSpecifications.hasCategory(criteria.category()));
        }
        if (StringUtils.hasText(criteria.city())) {
            spec = spec.and(EventSpecifications.inCity(criteria.city()));
        }
        if (criteria.from() != null) {
            spec = spec.and(EventSpecifications.startsAtOrAfter(criteria.from()));
        }
        if (criteria.to() != null) {
            spec = spec.and(EventSpecifications.startsAtOrBefore(criteria.to()));
        }
        return PageResponse.from(eventRepository.findAll(spec, pageable).map(eventMapper::toSummary));
    }

    @Transactional(readOnly = true)
    public EventDetailResponse getPublished(Long eventId) {
        Event event = eventRepository.findByIdAndStatus(eventId, EventStatus.PUBLISHED)
                .orElseThrow(() -> new ResourceNotFoundException("Event not found with id " + eventId));
        List<TicketCategory> categories = categoryRepository.findByEventIdOrderByPriceAsc(eventId);
        return eventMapper.toDetail(event, categoryMapper.toResponses(categories));
    }
}