package com.evexa.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties(prefix = "evexa.bootstrap.admin")
public record BootstrapAdminProperties(
        @DefaultValue("false") boolean enabled,
        String email,
        String password,
        @DefaultValue("Evexa Admin") String fullName
) {
}