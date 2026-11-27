package com.evexa.controller;

import com.evexa.payment.PayHereNotification;
import com.evexa.service.PayHereNotificationService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Public endpoint called by PayHere's servers (form-encoded). Trust comes from the signature, not from a login. */
@RestController
@RequestMapping("/api/v1/payments/payhere")
@RequiredArgsConstructor
public class PayHereNotifyController {

    private final PayHereNotificationService notificationService;

    @PostMapping(value = "/notify", consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE)
    public ResponseEntity<Void> receive(
            @RequestParam("merchant_id") String merchantId,
            @RequestParam("order_id") String orderId,
            @RequestParam(value = "payment_id", required = false) String paymentId,
            @RequestParam("payhere_amount") String amount,
            @RequestParam("payhere_currency") String currency,
            @RequestParam("status_code") String statusCode,
            @RequestParam("md5sig") String signature,
            @RequestParam(value = "status_message", required = false) String statusMessage) {
        notificationService.handle(new PayHereNotification(
                merchantId, orderId, paymentId, amount, currency, statusCode, signature, statusMessage));
        return ResponseEntity.ok().build();
    }
}