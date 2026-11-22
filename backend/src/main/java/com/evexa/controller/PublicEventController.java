package com.evexa.controller;

import com.evexa.dto.request.EventSearchCriteria;
import com.evexa.dto.response.EventDetailResponse;
import com.evexa.dto.response.EventSummaryResponse;
import com.evexa.dto.response.PageResponse;
import com.evexa.model.enums.EventCategory;
import com.evexa.service.EventSearchService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;

@RestController
@RequestMapping("/api/v1/events")
@RequiredArgsConstructor
public class PublicEventController {

    private final EventSearchService searchService;

    @GetMapping
    public PageResponse<EventSummaryResponse> search(
            @RequestParam(name = "q", required = false) String query,
            @RequestParam(required = false) EventCategory category,
            @RequestParam(required = false) String city,
            @RequestParam(required = false) Instant from,
            @RequestParam(required = false) Instant to,
            @PageableDefault(size = 12, sort = "startTime", direction = Sort.Direction.ASC) Pageable pageable) {
        return searchService.search(new EventSearchCriteria(query, category, city, from, to), pageable);
    }

    @GetMapping("/{id}")
    public EventDetailResponse get(@PathVariable Long id) {
        return searchService.getPublished(id);
    }
}