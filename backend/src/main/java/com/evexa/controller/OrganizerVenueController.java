package com.evexa.controller;

import com.evexa.dto.request.AddSectionRequest;
import com.evexa.dto.request.VenueRequest;
import com.evexa.dto.response.PageResponse;
import com.evexa.dto.response.SectionResponse;
import com.evexa.dto.response.VenueDetailResponse;
import com.evexa.dto.response.VenueSummaryResponse;
import com.evexa.security.CurrentUser;
import com.evexa.service.VenueService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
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
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/organizer/venues")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ORGANIZER')")
public class OrganizerVenueController {

    private final VenueService venueService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public VenueSummaryResponse create(@Valid @RequestBody VenueRequest request,
                                       @AuthenticationPrincipal Jwt jwt) {
        return venueService.create(CurrentUser.id(jwt), request);
    }

    @GetMapping
    public PageResponse<VenueSummaryResponse> list(@AuthenticationPrincipal Jwt jwt,
                                                   @PageableDefault(size = 20, sort = "name") Pageable pageable) {
        return venueService.list(CurrentUser.id(jwt), pageable);
    }

    @GetMapping("/{id}")
    public VenueDetailResponse get(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        return venueService.get(CurrentUser.id(jwt), id);
    }

    @PutMapping("/{id}")
    public VenueSummaryResponse update(@PathVariable Long id,
                                       @Valid @RequestBody VenueRequest request,
                                       @AuthenticationPrincipal Jwt jwt) {
        return venueService.update(CurrentUser.id(jwt), id, request);
    }

    @PostMapping("/{id}/sections")
    @ResponseStatus(HttpStatus.CREATED)
    public SectionResponse addSection(@PathVariable Long id,
                                      @Valid @RequestBody AddSectionRequest request,
                                      @AuthenticationPrincipal Jwt jwt) {
        return venueService.addSection(CurrentUser.id(jwt), id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        venueService.delete(CurrentUser.id(jwt), id);
    }
}