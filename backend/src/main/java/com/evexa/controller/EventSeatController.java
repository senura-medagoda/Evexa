package com.evexa.controller;

import com.evexa.dto.response.EventSeatResponse;
import com.evexa.service.SeatMapService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/events/{eventId}/seats")
@RequiredArgsConstructor
public class EventSeatController {

    private final SeatMapService seatMapService;

    @GetMapping
    public List<EventSeatResponse> seatMap(@PathVariable Long eventId) {
        return seatMapService.seatMap(eventId);
    }
}