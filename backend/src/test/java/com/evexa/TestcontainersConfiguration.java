package com.evexa;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.mysql.MySQLContainer;

@TestConfiguration(proxyBeanMethods = false)
public class TestcontainersConfiguration {

    @Bean
    @ServiceConnection
    MySQLContainer mysqlContainer() {
        return new MySQLContainer("mysql:8.4")
                // First-time initialization of a fresh MySQL can be slow on some machines.
                .withStartupTimeoutSeconds(600)
                .withConnectTimeoutSeconds(600)
                // Don't retry 3 times: one long wait is enough.
                .withStartupAttempts(1)
                // Keep the container between test runs (needs the setting in Fix 2).
                .withReuse(true);
    }
}