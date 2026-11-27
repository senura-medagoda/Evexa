package com.evexa.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CheckoutRequest(

        @NotBlank(message = "Phone number is required")
        @Size(max = 20, message = "Phone number must be at most 20 characters")
        String phone,

        @NotBlank(message = "Address is required")
        @Size(max = 200, message = "Address must be at most 200 characters")
        String address,

        @NotBlank(message = "City is required")
        @Size(max = 60, message = "City must be at most 60 characters")
        String city
) {
}