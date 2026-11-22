package com.evexa.controller;

import com.evexa.dto.request.EventRequest;
import com.evexa.dto.request.TicketCategoryRequest;
import com.evexa.dto.request.UpdateTicketCategoryRequest;
import com.evexa.dto.response.EventDetailResponse;
import com.evexa.dto.response.EventSummaryResponse;
import com.evexa.dto.response.PageResponse;
import com.evexa.dto.response.TicketCategoryResponse;
import com.evexa.model.enums.EventStatus;
import com.evexa.security.CurrentUser;
import com.evexa.service.EventService;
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
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/organizer/events")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ORGANIZER')")
public class OrganizerEventController {

    private final EventService eventService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public EventDetailResponse create(@Valid @RequestBody EventRequest request,
                                      @AuthenticationPrincipal Jwt jwt) {
        return eventService.create(CurrentUser.id(jwt), request);
    }

    @GetMapping
    public PageResponse<EventSummaryResponse> list(
            @RequestParam(required = false) EventStatus status,
            @AuthenticationPrincipal Jwt jwt,
            @PageableDefault(size = 20, sort = "startTime", direction = Sort.Direction.DESC) Pageable pageable) {
        return eventService.list(CurrentUser.id(jwt), status, pageable);
    }

    @GetMapping("/{id}")
    public EventDetailResponse get(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        return eventService.get(CurrentUser.id(jwt), id);
    }

    @PutMapping("/{id}")
    public EventDetailResponse update(@PathVariable Long id,
                                      @Valid @RequestBody EventRequest request,
                                      @AuthenticationPrincipal Jwt jwt) {
        return eventService.update(CurrentUser.id(jwt), id, request);
    }

    @PostMapping("/{id}/categories")
    @ResponseStatus(HttpStatus.CREATED)
    public TicketCategoryResponse addCategory(@PathVariable Long id,
                                              @Valid @RequestBody TicketCategoryRequest request,
                                              @AuthenticationPrincipal Jwt jwt) {
        return eventService.addCategory(CurrentUser.id(jwt), id, request);
    }

    @PutMapping("/{id}/categories/{categoryId}")
    public TicketCategoryResponse updateCategory(@PathVariable Long id,
                                                 @PathVariable Long categoryId,
                                                 @Valid @RequestBody UpdateTicketCategoryRequest request,
                                                 @AuthenticationPrincipal Jwt jwt) {
        return eventService.updateCategory(CurrentUser.id(jwt), id, categoryId, request);
    }

    @DeleteMapping("/{id}/categories/{categoryId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteCategory(@PathVariable Long id,
                               @PathVariable Long categoryId,
                               @AuthenticationPrincipal Jwt jwt) {
        eventService.deleteCategory(CurrentUser.id(jwt), id, categoryId);
    }

    @PostMapping("/{id}/publish")
    public EventDetailResponse publish(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        return eventService.publish(CurrentUser.id(jwt), id);
    }

    @PostMapping("/{id}/unpublish")
    public EventDetailResponse unpublish(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        return eventService.unpublish(CurrentUser.id(jwt), id);
    }

    @PostMapping("/{id}/cancel")
    public EventDetailResponse cancel(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        return eventService.cancel(CurrentUser.id(jwt), id);
    }
}