package com.evexa;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.mysql.MySQLContainer;

import java.util.Map;

@TestConfiguration(proxyBeanMethods = false)
public class TestcontainersConfiguration {

    @Bean
    @ServiceConnection
    MySQLContainer mysqlContainer() {
        return new MySQLContainer("mysql:8.4")
                .withTmpFs(Map.of("/var/lib/mysql", "rw"))
                .withCommand("--skip-log-bin", "--innodb-flush-log-at-trx-commit=0",
                        "--innodb-doublewrite=OFF", "--innodb-redo-log-capacity=33554432");
    }
}