package com.evexa.service;

import com.evexa.dto.response.EventSeatResponse;
import com.evexa.exception.ResourceNotFoundException;
import com.evexa.model.enums.EventStatus;
import com.evexa.repository.EventRepository;
import com.evexa.repository.EventSeatRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.List;

@Service
@RequiredArgsConstructor
public class SeatMapService {

    private final EventRepository eventRepository;
    private final EventSeatRepository eventSeatRepository;
    private final Clock clock;

    /** Every seat of a published event with its live status. Expired holds already show as AVAILABLE. */
    @Transactional(readOnly = true)
    public List<EventSeatResponse> seatMap(Long eventId) {
        if (!eventRepository.existsByIdAndStatus(eventId, EventStatus.PUBLISHED)) {
            throw new ResourceNotFoundException("Event not found with id " + eventId);
        }
        Instant now = Instant.now(clock);
        return eventSeatRepository.findByEventIdOrderByVenueSeatIdAsc(eventId).stream()
                .map(seat -> new EventSeatResponse(
                        seat.getId(),
                        seat.getSectionName(),
                        seat.getRowLabel(),
                        seat.getSeatNumber(),
                        seat.getCategoryName(),
                        seat.getPrice(),
                        seat.effectiveStatusAt(now)))
                .toList();
    }
}