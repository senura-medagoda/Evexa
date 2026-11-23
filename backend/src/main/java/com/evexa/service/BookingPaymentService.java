package com.evexa.service;

import com.evexa.dto.request.PayRequest;
import com.evexa.dto.response.BookingResponse;
import com.evexa.exception.BadRequestException;
import com.evexa.exception.BusinessRuleException;
import com.evexa.exception.DuplicateResourceException;
import com.evexa.exception.PaymentFailedException;
import com.evexa.exception.ResourceNotFoundException;
import com.evexa.mapper.BookingMapper;
import com.evexa.model.Booking;
import com.evexa.model.Payment;
import com.evexa.model.enums.BookingStatus;
import com.evexa.model.enums.PaymentStatus;
import com.evexa.payment.ChargeRequest;
import com.evexa.payment.PaymentGateway;
import com.evexa.payment.PaymentGatewayException;
import com.evexa.payment.PaymentResult;
import com.evexa.repository.BookingItemRepository;
import com.evexa.repository.BookingRepository;
import com.evexa.repository.EventSeatRepository;
import com.evexa.repository.PaymentRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

/**
 * Pays for a booking in three phases so that no database lock is ever held while the external
 * payment provider is being called:
 *
 * 1. begin    (short transaction): validate, record a PENDING payment with the idempotency key
 * 2. charge   (no transaction):    call the gateway
 * 3. complete (short transaction): mark seats SOLD and the booking CONFIRMED, or record the failure
 *
 * This method itself is deliberately NOT @Transactional: it drives the transactions explicitly.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class BookingPaymentService {

    private static final String CURRENCY = "LKR";
    private static final int MAX_KEY_LENGTH = 64;

    private final BookingRepository bookingRepository;
    private final BookingItemRepository bookingItemRepository;
    private final EventSeatRepository eventSeatRepository;
    private final PaymentRepository paymentRepository;
    private final PaymentGateway paymentGateway;
    private final BookingMapper bookingMapper;
    private final TransactionTemplate transactionTemplate;
    private final Clock clock;

    public BookingResponse pay(Long customerId, Long bookingId, String idempotencyKey, PayRequest request) {
        validateKey(idempotencyKey);

        // Phase 1
        Attempt attempt = Objects.requireNonNull(
                transactionTemplate.execute(status -> beginPayment(customerId, bookingId, idempotencyKey)));
        if (attempt.outcome() == Outcome.ALREADY_SUCCEEDED) {
            return loadResponse(customerId, bookingId);
        }
        if (attempt.outcome() == Outcome.ALREADY_FAILED) {
            throw new PaymentFailedException(attempt.failureReason());
        }

        // Phase 2
        PaymentResult result = charge(attempt, bookingId, request.paymentToken());

        // Phase 3
        Completion completion = Objects.requireNonNull(transactionTemplate.execute(
                status -> completePayment(status, bookingId, attempt.paymentId(), result)));

        return switch (completion.status()) {
            case CONFIRMED -> loadResponse(customerId, bookingId);
            case DECLINED -> throw new PaymentFailedException(completion.reason());
            case HOLD_LOST -> {
                compensate(attempt.paymentId(), result.gatewayReference());
                throw new BusinessRuleException(
                        "Your seat hold expired while the payment was being processed. The payment has been refunded.");
            }
        };
    }

    // ---------- phase 1 ----------

    private Attempt beginPayment(Long customerId, Long bookingId, String idempotencyKey) {
        // Locking the booking row serializes concurrent payment attempts for the same booking.
        Booking booking = bookingRepository.findOwnedForUpdate(bookingId, customerId)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found with id " + bookingId));

        Optional<Payment> existing = paymentRepository.findByBookingIdAndIdempotencyKey(bookingId, idempotencyKey);
        if (existing.isPresent()) {
            return replay(existing.get());
        }

        if (booking.getStatus() == BookingStatus.CONFIRMED) {
            throw new BusinessRuleException("This booking has already been paid.");
        }
        if (booking.getStatus() != BookingStatus.PENDING) {
            throw new BusinessRuleException("This booking is "
                    + booking.getStatus().name().toLowerCase(Locale.ROOT) + " and cannot be paid.");
        }
        if (!booking.getExpiresAt().isAfter(Instant.now(clock))) {
            throw new BusinessRuleException("The seat hold has expired. Please select your seats again.");
        }
        if (paymentRepository.existsByBookingIdAndStatus(bookingId, PaymentStatus.PENDING)) {
            throw new DuplicateResourceException("Another payment for this booking is already in progress.");
        }

        Payment payment = paymentRepository.save(Payment.builder()
                .bookingId(bookingId)
                .amount(booking.getTotalAmount())
                .currency(CURRENCY)
                .status(PaymentStatus.PENDING)
                .idempotencyKey(idempotencyKey)
                .build());
        return new Attempt(Outcome.PROCEED, payment.getId(), payment.getAmount(), null);
    }

    /** The same idempotency key was used before: answer with the stored outcome and charge nothing. */
    private static Attempt replay(Payment payment) {
        return switch (payment.getStatus()) {
            case SUCCEEDED -> new Attempt(Outcome.ALREADY_SUCCEEDED, payment.getId(), payment.getAmount(), null);
            case PENDING -> throw new DuplicateResourceException(
                    "A payment with this idempotency key is already in progress.");
            case FAILED, REFUNDED -> new Attempt(
                    Outcome.ALREADY_FAILED, payment.getId(), payment.getAmount(), payment.getFailureReason());
        };
    }

    // ---------- phase 2 ----------

    private PaymentResult charge(Attempt attempt, Long bookingId, String paymentToken) {
        ChargeRequest chargeRequest = new ChargeRequest(attempt.amount(), CURRENCY, paymentToken,
                "evexa-booking-" + bookingId + "-payment-" + attempt.paymentId());
        try {
            return paymentGateway.charge(chargeRequest);
        } catch (PaymentGatewayException ex) {
            log.warn("Payment provider error for booking {}", bookingId, ex);
            return PaymentResult.declined("The payment provider is unavailable. Please try again.");
        }
    }

    // ---------- phase 3 ----------

    private Completion completePayment(TransactionStatus transaction, Long bookingId, Long paymentId,
                                       PaymentResult result) {
        Booking booking = bookingRepository.findByIdForUpdate(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found with id " + bookingId));
        Payment payment = paymentRepository.findById(paymentId)
                .orElseThrow(() -> new ResourceNotFoundException("Payment not found with id " + paymentId));

        if (!result.success()) {
            payment.setStatus(PaymentStatus.FAILED);
            payment.setFailureReason(result.failureReason());
            return new Completion(CompletionStatus.DECLINED, result.failureReason());
        }

        Instant now = Instant.now(clock);
        boolean holdStillValid = booking.getStatus() == BookingStatus.PENDING && booking.getExpiresAt().isAfter(now);
        if (holdStillValid) {
            int sold = eventSeatRepository.markHeldSeatsSold(bookingId, now);
            long expected = bookingItemRepository.countByBookingId(bookingId);
            if (sold == expected) {
                booking.setStatus(BookingStatus.CONFIRMED);
                booking.setConfirmedAt(now);
                payment.setStatus(PaymentStatus.SUCCEEDED);
                payment.setGatewayReference(result.gatewayReference());
                return new Completion(CompletionStatus.CONFIRMED, null);
            }
            // Not every seat could be sold: undo what this transaction did so far.
            transaction.setRollbackOnly();
        }
        return new Completion(CompletionStatus.HOLD_LOST, "The seat hold was lost during payment.");
    }

    /** The customer was charged but the booking cannot be confirmed: give the money back. */
    private void compensate(Long paymentId, String gatewayReference) {
        boolean refunded = true;
        try {
            paymentGateway.refund(gatewayReference);
        } catch (RuntimeException ex) {
            refunded = false;
            log.error("REFUND FAILED for payment {} (gateway reference {}): manual reconciliation required",
                    paymentId, gatewayReference, ex);
        }
        boolean refundSucceeded = refunded;
        transactionTemplate.executeWithoutResult(status -> {
            Payment payment = paymentRepository.findById(paymentId)
                    .orElseThrow(() -> new ResourceNotFoundException("Payment not found with id " + paymentId));
            payment.setGatewayReference(gatewayReference);
            if (refundSucceeded) {
                payment.setStatus(PaymentStatus.REFUNDED);
                payment.setFailureReason("The seat hold expired during payment.");
            } else {
                payment.setStatus(PaymentStatus.FAILED);
                payment.setFailureReason("Charged but not confirmed, and the refund failed. Manual review required.");
            }
        });
    }

    // ---------- helpers ----------

    private BookingResponse loadResponse(Long customerId, Long bookingId) {
        Booking booking = bookingRepository.findByIdAndCustomerId(bookingId, customerId)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found with id " + bookingId));
        return bookingMapper.toResponse(booking, bookingItemRepository.findByBookingIdOrderByIdAsc(bookingId));
    }

    private static void validateKey(String idempotencyKey) {
        if (idempotencyKey == null || idempotencyKey.isBlank() || idempotencyKey.length() > MAX_KEY_LENGTH) {
            throw new BadRequestException("The Idempotency-Key header is required (at most 64 characters).");
        }
    }

    private enum Outcome {
        PROCEED, ALREADY_SUCCEEDED, ALREADY_FAILED
    }

    private enum CompletionStatus {
        CONFIRMED, DECLINED, HOLD_LOST
    }

    private record Attempt(Outcome outcome, Long paymentId, BigDecimal amount, String failureReason) {
    }

    private record Completion(CompletionStatus status, String reason) {
    }
}