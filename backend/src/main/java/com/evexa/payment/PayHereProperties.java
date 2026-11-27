package com.evexa.payment;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;

@Validated
@ConfigurationProperties(prefix = "evexa.payhere")
public record PayHereProperties(
        @NotBlank(message = "evexa.payhere.merchant-id must be set (see Day 4, Part 2)") String merchantId,
        @NotBlank(message = "evexa.payhere.merchant-secret must be set (see Day 4, Part 2)") String merchantSecret,
        /** Business App credentials, needed only for refunds. */
        String appId,
        String appSecret,
        @DefaultValue("true") boolean sandbox,
        @NotBlank String returnUrl,
        @NotBlank String cancelUrl,
        @NotBlank String notifyUrl,
        @NotBlank @DefaultValue("LKR") String currency,
        @NotNull @DefaultValue("PT15M") Duration checkoutWindow,
        @Min(1) @DefaultValue("3") int maxPaymentAttempts,
        @Min(1) @DefaultValue("5") int maxRefundAttempts
) {

    /** Where the customer's browser POSTs the payment form. */
    public String checkoutUrl() {
        return apiBaseUrl() + "/pay/checkout";
    }

    public String apiBaseUrl() {
        return sandbox ? "https://sandbox.payhere.lk" : "https://www.payhere.lk";
    }
}