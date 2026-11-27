package com.evexa.service;

import com.evexa.model.Payment;
import com.evexa.model.enums.PaymentStatus;
import com.evexa.payment.PayHereProperties;
import com.evexa.payment.RefundGateway;
import com.evexa.payment.RefundResult;
import com.evexa.repository.PaymentRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.List;

/**
 * Refunds are a durable intent: a payment is marked REFUND_PENDING inside the business transaction,
 * and this service later turns the intent into money movement.
 * Each attempt is three steps: claim (short transaction) -> call PayHere (NO transaction) -> record (short transaction).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RefundService {

    private static final int BATCH_SIZE = 50;

    private final PaymentRepository paymentRepository;
    private final RefundGateway refundGateway;
    private final TransactionTemplate transactionTemplate;
    private final PayHereProperties properties;
    private final Clock clock;

    private record Claim(Long paymentId, String gatewayReference, BigDecimal amount, String reason, int attempt) {
    }

    /** Call this inside the caller's transaction; the job does the rest. */
    public void markForRefund(Payment payment, String reason) {
        payment.setStatus(PaymentStatus.REFUND_PENDING);
        payment.setFailureReason(truncate(reason));
    }

    /** Returns how many refunds succeeded in this run. */
    public int processPendingRefunds() {
        List<Long> ids = paymentRepository.findRefundableIds(
                PaymentStatus.REFUND_PENDING, properties.maxRefundAttempts(), PageRequest.of(0, BATCH_SIZE));
        int refunded = 0;
        for (Long id : ids) {
            try {
                if (processOne(id)) {
                    refunded++;
                }
            } catch (RuntimeException ex) {
                log.error("Refund processing failed for payment {}", id, ex);
            }
        }
        return refunded;
    }

    private boolean processOne(Long paymentId) {
        Claim claim = transactionTemplate.execute(status -> claim(paymentId));
        if (claim == null) {
            return false; // someone else took it, or it is no longer pending
        }

        RefundResult result;
        if (claim.gatewayReference() == null) {
            result = RefundResult.failure("No PayHere payment id is recorded for this payment.");
        } else {
            try {
                result = refundGateway.refund(claim.gatewayReference(), claim.amount(), claim.reason());
            } catch (RuntimeException ex) {
                result = RefundResult.failure("Unexpected error: " + ex.getMessage());
            }
        }

        RefundResult outcome = result;
        return Boolean.TRUE.equals(transactionTemplate.execute(status -> finish(claim, outcome)));
    }

    private Claim claim(Long paymentId) {
        Payment payment = paymentRepository.findById(paymentId).orElse(null);
        if (payment == null || payment.getStatus() != PaymentStatus.REFUND_PENDING) {
            return null;
        }
        int expected = payment.getRefundAttempts();
        if (paymentRepository.startRefundAttempt(paymentId, expected, Instant.now(clock)) == 0) {
            return null;
        }
        String reason = payment.getFailureReason() == null ? "Refund" : payment.getFailureReason();
        return new Claim(paymentId, payment.getGatewayReference(), payment.getAmount(), reason, expected + 1);
    }

    private boolean finish(Claim claim, RefundResult result) {
        Payment payment = paymentRepository.findById(claim.paymentId()).orElseThrow();
        if (payment.getStatus() != PaymentStatus.REFUND_PENDING) {
            return false;
        }
        if (result.success()) {
            payment.setStatus(PaymentStatus.REFUNDED);
            payment.setRefundReference(result.reference());
            payment.setRefundedAt(Instant.now(clock));
            return true;
        }
        payment.setFailureReason(truncate("Refund attempt " + claim.attempt() + " failed: " + result.message()));
        if (claim.attempt() >= properties.maxRefundAttempts()) {
            payment.setStatus(PaymentStatus.REFUND_FAILED);
            log.error("Refund for payment {} gave up after {} attempts; manual action needed",
                    claim.paymentId(), claim.attempt());
        }
        return false;
    }

    private static String truncate(String text) {
        return text == null || text.length() <= 255 ? text : text.substring(0, 255);
    }
}