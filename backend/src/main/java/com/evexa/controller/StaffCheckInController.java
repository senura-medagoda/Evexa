package com.evexa.controller;

import com.evexa.dto.request.CheckInRequest;
import com.evexa.dto.response.CheckInResponse;
import com.evexa.security.CurrentUser;
import com.evexa.service.CheckInService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/staff")
@RequiredArgsConstructor
@PreAuthorize("hasRole('STAFF')")
public class StaffCheckInController {

    private final CheckInService checkInService;

    @PostMapping("/check-in")
    public CheckInResponse checkIn(@Valid @RequestBody CheckInRequest request,
                                   @AuthenticationPrincipal Jwt jwt) {
        return checkInService.checkIn(CurrentUser.id(jwt), request);
    }
}