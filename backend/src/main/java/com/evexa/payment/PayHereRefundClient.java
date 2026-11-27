package com.evexa.payment;

import lombok.extern.slf4j.Slf4j;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;

/** Talks to PayHere's Merchant API. Never call it inside a database transaction. */
@Slf4j
@Component
public class PayHereRefundClient implements RefundGateway {

    private static final ParameterizedTypeReference<Map<String, Object>> MAP_TYPE =
            new ParameterizedTypeReference<>() {
            };

    private final PayHereProperties properties;
    private final RestClient restClient;

    public PayHereRefundClient(PayHereProperties properties) {
        this.properties = properties;
        HttpClient httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(httpClient);
        factory.setReadTimeout(Duration.ofSeconds(15));
        this.restClient = RestClient.builder()
                .baseUrl(properties.apiBaseUrl())
                .requestFactory(factory)
                .build();
    }

    @Override
    public RefundResult refund(String payHerePaymentId, BigDecimal amount, String reason) {
        if (isBlank(properties.appId()) || isBlank(properties.appSecret())) {
            return RefundResult.failure("PayHere app id / app secret are not configured.");
        }
        try {
            String token = fetchAccessToken();

            Map<String, Object> body = new LinkedHashMap<>();
            body.put("payment_id", payHerePaymentId);
            body.put("description", reason);
            body.put("amount", amount.setScale(2, RoundingMode.HALF_UP));

            Map<String, Object> response = restClient.post()
                    .uri("/merchant/v1/payment/refund")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .body(MAP_TYPE);

            if (response == null) {
                return RefundResult.failure("Empty response from PayHere.");
            }
            String status = String.valueOf(response.get("status"));
            String message = String.valueOf(response.get("msg"));
            if ("1".equals(status)) {
                return RefundResult.success(String.valueOf(response.get("data")));
            }
            return RefundResult.failure("PayHere status " + status + ": " + message);
        } catch (RestClientException | IllegalStateException ex) {
            log.warn("PayHere refund call failed for payment {}", payHerePaymentId, ex);
            return RefundResult.failure("PayHere call failed: " + ex.getMessage());
        }
    }

    /** Tokens last minutes and refunds are rare, so we simply fetch a fresh one each time. */
    private String fetchAccessToken() {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("grant_type", "client_credentials");

        Map<String, Object> response = restClient.post()
                .uri("/merchant/v1/oauth/token")
                .headers(headers -> headers.setBasicAuth(properties.appId(), properties.appSecret()))
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .body(form)
                .retrieve()
                .body(MAP_TYPE);

        Object token = response == null ? null : response.get("access_token");
        if (token == null) {
            throw new IllegalStateException("PayHere did not return an access token.");
        }
        return token.toString();
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}