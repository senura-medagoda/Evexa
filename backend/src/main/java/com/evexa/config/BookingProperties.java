package com.evexa.config;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;

@Validated
@ConfigurationProperties(prefix = "evexa.booking")
public record BookingProperties(
        @NotNull @DefaultValue("PT10M") Duration holdDuration,
        @Min(1) @DefaultValue("6") int maxSeatsPerBooking,
        @Min(1) @DefaultValue("3") int maxActiveHolds
) {
}