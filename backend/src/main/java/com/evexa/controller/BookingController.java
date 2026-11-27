package com.evexa.controller;

import com.evexa.dto.request.CheckoutRequest;
import com.evexa.dto.request.HoldSeatsRequest;
import com.evexa.dto.response.BookingResponse;
import com.evexa.dto.response.BookingSummaryResponse;
import com.evexa.dto.response.CheckoutResponse;
import com.evexa.dto.response.PageResponse;
import com.evexa.model.enums.BookingStatus;
import com.evexa.security.CurrentUser;
import com.evexa.service.BookingCancellationService;
import com.evexa.service.BookingService;
import com.evexa.service.CheckoutService;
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
    private final CheckoutService checkoutService;
    private final BookingCancellationService cancellationService;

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

    /** Returns the signed form data; the browser then POSTs it to PayHere. */
    @PostMapping("/{id}/checkout")
    public CheckoutResponse checkout(@PathVariable Long id,
                                     @Valid @RequestBody CheckoutRequest request,
                                     @AuthenticationPrincipal Jwt jwt) {
        return checkoutService.checkout(CurrentUser.id(jwt), id, request);
    }

    /** Cancels a PAID booking (refund follows). Unpaid holds are released with DELETE. */
    @PostMapping("/{id}/cancel")
    public BookingResponse cancel(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        return cancellationService.cancelPaidBooking(CurrentUser.id(jwt), id);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void release(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        bookingService.releaseHold(CurrentUser.id(jwt), id);
    }
}