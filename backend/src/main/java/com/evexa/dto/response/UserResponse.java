package com.evexa.dto.response;

import com.evexa.model.enums.Role;
import com.evexa.model.enums.UserStatus;

import java.time.Instant;

public record UserResponse(
        Long id,
        String fullName,
        String email,
        Role role,
        UserStatus status,
        Instant createdAt
) {
}