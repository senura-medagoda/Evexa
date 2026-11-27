package com.evexa.payment;

import java.math.BigDecimal;

/** Sends money back to the customer. The interface lets tests swap in a fake. */
public interface RefundGateway {

    RefundResult refund(String payHerePaymentId, BigDecimal amount, String reason);
}