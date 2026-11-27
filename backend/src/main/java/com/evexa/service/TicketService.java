package com.evexa.service;

import com.evexa.dto.response.TicketResponse;
import com.evexa.exception.BusinessRuleException;
import com.evexa.exception.ResourceNotFoundException;
import com.evexa.model.Booking;
import com.evexa.model.BookingItem;
import com.evexa.model.Event;
import com.evexa.model.Ticket;
import com.evexa.model.enums.TicketStatus;
import com.evexa.repository.BookingItemRepository;
import com.evexa.repository.BookingRepository;
import com.evexa.repository.TicketRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class TicketService {

    private static final SecureRandom RANDOM = new SecureRandom();

    private final TicketRepository ticketRepository;
    private final BookingItemRepository bookingItemRepository;
    private final BookingRepository bookingRepository;
    private final QrCodeService qrCodeService;

    /** One ticket per seat. Runs inside the payment-confirmation transaction: no payment, no tickets. */
    @Transactional
    public void issueTickets(Booking booking) {
        Long eventId = booking.getEvent().getId();
        List<Ticket> tickets = new ArrayList<>();
        for (BookingItem item : bookingItemRepository.findByBookingIdOrderByIdAsc(booking.getId())) {
            tickets.add(Ticket.builder()
                    .bookingId(booking.getId())
                    .bookingItemId(item.getId())
                    .eventId(eventId)
                    .code(newCode())
                    .status(TicketStatus.ACTIVE)
                    .build());
        }
        ticketRepository.saveAll(tickets);
    }

    @Transactional(readOnly = true)
    public List<TicketResponse> listForBooking(Long customerId, Long bookingId) {
        Booking booking = bookingRepository.findByIdAndCustomerId(bookingId, customerId)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found with id " + bookingId));
        Event event = booking.getEvent();
        Map<Long, BookingItem> itemsById = bookingItemRepository.findByBookingIdOrderByIdAsc(bookingId).stream()
                .collect(Collectors.toMap(BookingItem::getId, Function.identity()));

        return ticketRepository.findByBookingIdOrderByIdAsc(bookingId).stream()
                .map(ticket -> {
                    BookingItem item = itemsById.get(ticket.getBookingItemId());
                    return new TicketResponse(ticket.getId(), bookingId, event.getId(), event.getTitle(),
                            event.getStartTime(), item.getSectionName(), item.getRowLabel(), item.getSeatNumber(),
                            item.getCategoryName(), ticket.getCode(), ticket.getStatus(), ticket.getUsedAt());
                })
                .toList();
    }

    @Transactional(readOnly = true)
    public byte[] qrPng(Long customerId, Long ticketId) {
        Ticket ticket = ticketRepository.findOwnedById(ticketId, customerId)
                .orElseThrow(() -> new ResourceNotFoundException("Ticket not found with id " + ticketId));
        if (ticket.getStatus() != TicketStatus.ACTIVE) {
            throw new BusinessRuleException("This ticket is no longer valid for entry.");
        }
        return qrCodeService.png(ticket.getCode());
    }

    /** 128 random bits as 32 hex characters: unguessable, and easy to type if a scan fails. */
    private static String newCode() {
        byte[] bytes = new byte[16];
        RANDOM.nextBytes(bytes);
        return HexFormat.of().formatHex(bytes);
    }
}