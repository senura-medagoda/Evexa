package com.evexa.service;

import com.evexa.config.TicketingProperties;
import com.evexa.dto.request.CheckInRequest;
import com.evexa.dto.response.CheckInResponse;
import com.evexa.exception.BusinessRuleException;
import com.evexa.exception.ConflictException;
import com.evexa.exception.ResourceNotFoundException;
import com.evexa.model.BookingItem;
import com.evexa.model.Event;
import com.evexa.model.Ticket;
import com.evexa.model.enums.TicketStatus;
import com.evexa.repository.BookingItemRepository;
import com.evexa.repository.EventRepository;
import com.evexa.repository.TicketRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;

@Service
@RequiredArgsConstructor
public class CheckInService {

    private final TicketRepository ticketRepository;
    private final EventRepository eventRepository;
    private final BookingItemRepository bookingItemRepository;
    private final TicketingProperties properties;
    private final Clock clock;

    @Transactional
    public CheckInResponse checkIn(Long staffId, CheckInRequest request) {
        Instant now = Instant.now(clock);

        Ticket ticket = ticketRepository.findByCode(request.code().trim())
                .orElseThrow(() -> new ResourceNotFoundException("Ticket not found."));
        if (!ticket.getEventId().equals(request.eventId())) {
            throw new BusinessRuleException("This ticket is for a different event.");
        }
        if (ticket.getStatus() == TicketStatus.CANCELLED) {
            throw new BusinessRuleException("This ticket has been cancelled.");
        }
        if (ticket.getStatus() == TicketStatus.USED) {
            throw new ConflictException("This ticket was already used at " + ticket.getUsedAt() + ".");
        }

        Event event = eventRepository.findById(ticket.getEventId())
                .orElseThrow(() -> new ResourceNotFoundException("Event not found."));
        Instant opensAt = event.getStartTime().minus(properties.checkInOpensBefore());
        if (now.isBefore(opensAt)) {
            throw new BusinessRuleException("Check-in has not opened yet. It opens "
                    + properties.checkInOpensBefore().toHours() + " hours before the event.");
        }
        if (!now.isBefore(event.getEndTime())) {
            throw new BusinessRuleException("The event has ended.");
        }

        if (ticketRepository.markUsed(ticket.getId(), staffId, now) == 0) {
            // The update lost the race. A plain read would show the old snapshot, so use a locking read.
            String currentStatus = ticketRepository.findStatusForShare(ticket.getId()).orElse("");
            if (TicketStatus.USED.name().equals(currentStatus)) {
                throw new ConflictException("This ticket was already used.");
            }
            throw new BusinessRuleException("This ticket is not valid for entry.");
        }

        BookingItem item = bookingItemRepository.findById(ticket.getBookingItemId()).orElseThrow();
        return new CheckInResponse(ticket.getId(), event.getTitle(), item.getSectionName(), item.getRowLabel(),
                item.getSeatNumber(), item.getCategoryName(), now);
    }
}