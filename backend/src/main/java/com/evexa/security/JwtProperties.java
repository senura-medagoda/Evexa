package com.evexa.security;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;

@Validated
@ConfigurationProperties(prefix = "evexa.jwt")
public record JwtProperties(

        @NotBlank
        @Size(min = 32, message = "evexa.jwt.secret must be at least 32 characters (256 bits) for HS256")
        String secret,

        @NotBlank
        String issuer,

        @NotNull
        Duration accessTokenTtl
) {
}