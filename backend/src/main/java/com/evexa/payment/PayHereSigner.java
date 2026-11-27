package com.evexa.payment;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Locale;

/**
 * Computes and checks the two signatures PayHere defines. MD5 is PayHere's choice, not ours:
 * it is acceptable here only because the merchant secret (never sent over the wire) is part of the hashed text.
 */
public final class PayHereSigner {

    private PayHereSigner() {
    }

    /** hash = UPPER(md5(merchant_id + order_id + amount + currency + UPPER(md5(merchant_secret)))) */
    public static String checkoutHash(String merchantId, String orderId, BigDecimal amount,
                                      String currency, String merchantSecret) {
        String formattedAmount = amount.setScale(2, RoundingMode.HALF_UP).toPlainString();
        return md5Upper(merchantId + orderId + formattedAmount + currency + md5Upper(merchantSecret));
    }

    /** md5sig = UPPER(md5(merchant_id + order_id + payhere_amount + payhere_currency + status_code + UPPER(md5(secret)))) */
    public static String notifySignature(String merchantId, String orderId, String payhereAmount,
                                         String payhereCurrency, String statusCode, String merchantSecret) {
        return md5Upper(merchantId + orderId + payhereAmount + payhereCurrency + statusCode
                + md5Upper(merchantSecret));
    }

    /** Constant-time comparison, so the check does not leak how many leading characters matched. */
    public static boolean matches(String expected, String received) {
        if (expected == null || received == null) {
            return false;
        }
        byte[] a = expected.toUpperCase(Locale.ROOT).getBytes(StandardCharsets.UTF_8);
        byte[] b = received.trim().toUpperCase(Locale.ROOT).getBytes(StandardCharsets.UTF_8);
        return MessageDigest.isEqual(a, b);
    }

    static String md5Upper(String text) {
        try {
            byte[] digest = MessageDigest.getInstance("MD5").digest(text.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().withUpperCase().formatHex(digest);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("MD5 is not available in this JVM", ex);
        }
    }
}