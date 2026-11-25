package com.evexa.controller;

import com.evexa.dto.response.TicketResponse;
import com.evexa.security.CurrentUser;
import com.evexa.service.TicketService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
@PreAuthorize("hasRole('CUSTOMER')")
public class TicketController {

    private final TicketService ticketService;

    @GetMapping("/bookings/{bookingId}/tickets")
    public List<TicketResponse> tickets(@PathVariable Long bookingId, @AuthenticationPrincipal Jwt jwt) {
        return ticketService.listForBooking(CurrentUser.id(jwt), bookingId);
    }

    @GetMapping("/tickets/{ticketId}/qr")
    public ResponseEntity<byte[]> qr(@PathVariable Long ticketId, @AuthenticationPrincipal Jwt jwt) {
        byte[] png = ticketService.qrPng(CurrentUser.id(jwt), ticketId);
        return ResponseEntity.ok()
                .contentType(MediaType.IMAGE_PNG)
                .cacheControl(CacheControl.noStore())
                .body(png);
    }
}