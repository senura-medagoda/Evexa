package com.evexa.controller;

import com.evexa.dto.request.HoldSeatsRequest;
import com.evexa.dto.request.PayRequest;
import com.evexa.dto.response.BookingResponse;
import com.evexa.dto.response.BookingSummaryResponse;
import com.evexa.dto.response.PageResponse;
import com.evexa.model.enums.BookingStatus;
import com.evexa.security.CurrentUser;
import com.evexa.service.BookingPaymentService;
import com.evexa.service.BookingService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/bookings")
@RequiredArgsConstructor
@PreAuthorize("hasRole('CUSTOMER')")
public class BookingController {

    private final BookingService bookingService;
    private final BookingPaymentService paymentService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public BookingResponse hold(@Valid @RequestBody HoldSeatsRequest request,
                                @AuthenticationPrincipal Jwt jwt) {
        return bookingService.holdSeats(CurrentUser.id(jwt), request);
    }

    @GetMapping
    public PageResponse<BookingSummaryResponse> list(
            @RequestParam(required = false) BookingStatus status,
            @AuthenticationPrincipal Jwt jwt,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return bookingService.list(CurrentUser.id(jwt), status, pageable);
    }

    @GetMapping("/{id}")
    public BookingResponse get(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        return bookingService.get(CurrentUser.id(jwt), id);
    }

    @PostMapping("/{id}/pay")
    public BookingResponse pay(@PathVariable Long id,
                               @RequestHeader("Idempotency-Key") String idempotencyKey,
                               @Valid @RequestBody PayRequest request,
                               @AuthenticationPrincipal Jwt jwt) {
        return paymentService.pay(CurrentUser.id(jwt), id, idempotencyKey, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void release(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        bookingService.releaseHold(CurrentUser.id(jwt), id);
    }
}