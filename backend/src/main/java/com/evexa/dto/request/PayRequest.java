package com.evexa.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record PayRequest(

        @NotBlank(message = "Payment token is required")
        @Size(max = 100, message = "Payment token must be at most 100 characters")
        String paymentToken
) {
}