package com.evexa.service;

import com.evexa.exception.BadRequestException;
import com.evexa.model.Booking;
import com.evexa.model.Payment;
import com.evexa.model.enums.BookingStatus;
import com.evexa.model.enums.EventStatus;
import com.evexa.model.enums.PaymentStatus;
import com.evexa.payment.PayHereNotification;
import com.evexa.payment.PayHereProperties;
import com.evexa.payment.PayHereSigner;
import com.evexa.repository.BookingItemRepository;
import com.evexa.repository.BookingRepository;
import com.evexa.repository.EventSeatRepository;
import com.evexa.repository.PaymentRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.Optional;

/**
 * Handles PayHere's server-to-server notification: the ONLY thing that confirms a booking.
 * Lock order is always booking -> payment (same as checkout and cancellation), so no deadlocks.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PayHereNotificationService {

    private final PayHereProperties properties;
    private final PaymentRepository paymentRepository;
    private final BookingRepository bookingRepository;
    private final BookingItemRepository bookingItemRepository;
    private final EventSeatRepository eventSeatRepository;
    private final TicketService ticketService;
    private final RefundService refundService;
    private final Clock clock;

    @Transactional
    public void handle(PayHereNotification notification) {
        verifySignature(notification);

        Optional<Long> bookingId = paymentRepository.findBookingIdByOrderId(notification.orderId());
        if (bookingId.isEmpty()) {
            log.warn("PayHere notification for unknown order {}", notification.orderId());
            return;
        }

        // Lock the booking FIRST, then load the payment: the load happens after any waiting,
        // so a duplicate notification sees the result of the first one.
        Booking booking = bookingRepository.findByIdForUpdate(bookingId.get()).orElseThrow();
        Payment payment = paymentRepository.findByOrderId(notification.orderId()).orElseThrow();
        verifyAmount(payment, notification);

        switch (notification.statusCode()) {
            case "2" -> onSuccess(booking, payment, notification);
            case "0" -> log.info("Order {} is pending at PayHere", payment.getOrderId());
            case "-1", "-2" -> onFailure(payment, notification);
            case "-3" -> log.error("Order {} was charged back; manual handling required", payment.getOrderId());
            default -> log.warn("Order {}: unknown status code {}", payment.getOrderId(),
                    notification.statusCode());
        }
    }

    private void verifySignature(PayHereNotification n) {
        if (!properties.merchantId().equals(n.merchantId())) {
            throw new BadRequestException("Unknown merchant.");
        }
        String expected = PayHereSigner.notifySignature(n.merchantId(), n.orderId(), n.amount(),
                n.currency(), n.statusCode(), properties.merchantSecret());
        if (!PayHereSigner.matches(expected, n.signature())) {
            log.warn("Rejected PayHere notification with a bad signature for order {}", n.orderId());
            throw new BadRequestException("Invalid signature.");
        }
    }

    /** A valid signature with the wrong amount means a bug or misconfiguration, never something to confirm. */
    private void verifyAmount(Payment payment, PayHereNotification n) {
        BigDecimal received;
        try {
            received = new BigDecimal(n.amount());
        } catch (NumberFormatException ex) {
            throw new BadRequestException("Invalid amount.");
        }
        if (payment.getAmount().compareTo(received) != 0 || !payment.getCurrency().equals(n.currency())) {
            log.error("Order {}: expected {} {} but PayHere reported {} {}", payment.getOrderId(),
                    payment.getAmount(), payment.getCurrency(), n.amount(), n.currency());
            throw new BadRequestException("Amount or currency mismatch.");
        }
    }

    private void onSuccess(Booking booking, Payment payment, PayHereNotification n) {
        PaymentStatus current = payment.getStatus();
        if (current == PaymentStatus.SUCCEEDED || current == PaymentStatus.REFUND_PENDING
                || current == PaymentStatus.REFUNDED || current == PaymentStatus.REFUND_FAILED) {
            log.info("Duplicate success notification for order {} ignored", payment.getOrderId());
            return;
        }

        Instant now = Instant.now(clock);
        payment.setGatewayReference(n.paymentId());

        boolean confirmable = booking.getStatus() == BookingStatus.PENDING
                && booking.getExpiresAt().isAfter(now)
                && booking.getEvent().getStatus() == EventStatus.PUBLISHED;

        if (confirmable) {
            int sold = eventSeatRepository.markHeldSeatsSold(booking.getId(), now);
            long expected = bookingItemRepository.countByBookingId(booking.getId());
            if (sold != expected) {
                // Cannot happen while we hold the booking lock and the hold is valid; fail loudly if it does.
                throw new IllegalStateException("Seat state inconsistent for booking " + booking.getId());
            }
            booking.setStatus(BookingStatus.CONFIRMED);
            booking.setConfirmedAt(now);
            payment.setStatus(PaymentStatus.SUCCEEDED);
            ticketService.issueTickets(booking);
            return;
        }

        // The customer paid but we can no longer give them these seats: refund instead.
        String reason = booking.getStatus() == BookingStatus.CONFIRMED
                ? "Duplicate payment for an already paid booking."
                : "Payment received after the seat hold ended or the event stopped selling.";
        refundService.markForRefund(payment, reason);
        log.warn("Order {} paid but not confirmable; marked for refund", payment.getOrderId());
    }

    private void onFailure(Payment payment, PayHereNotification n) {
        if (payment.getStatus() != PaymentStatus.PENDING) {
            return;
        }
        payment.setStatus(PaymentStatus.FAILED);
        String message = n.statusMessage() == null || n.statusMessage().isBlank()
                ? "Payment failed or was cancelled at PayHere (status " + n.statusCode() + ")."
                : n.statusMessage();
        payment.setFailureReason(message.length() > 255 ? message.substring(0, 255) : message);
    }
}