package com.evexa.config;

import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;

@Validated
@ConfigurationProperties(prefix = "evexa.ticketing")
public record TicketingProperties(
        /** Customers may cancel a paid booking until this long before the event starts. */
        @NotNull @DefaultValue("PT24H") Duration cancellationCutoff,
        /** Check-in opens this long before the event starts. */
        @NotNull @DefaultValue("PT3H") Duration checkInOpensBefore
) {
}