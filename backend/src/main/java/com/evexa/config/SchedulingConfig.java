package com.evexa.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/** Turns on @Scheduled jobs. Tests set evexa.scheduling.enabled=false so no job runs behind their back. */
@Configuration
@EnableScheduling
@ConditionalOnProperty(name = "evexa.scheduling.enabled", havingValue = "true", matchIfMissing = true)
public class SchedulingConfig {
}