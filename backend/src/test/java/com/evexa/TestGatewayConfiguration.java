package com.evexa;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

@TestConfiguration(proxyBeanMethods = false)
public class TestGatewayConfiguration {

    /** @Primary wins over the real PayHereRefundClient, so tests never call the internet. */
    @Bean
    @Primary
    FakeRefundGateway fakeRefundGateway() {
        return new FakeRefundGateway();
    }
}