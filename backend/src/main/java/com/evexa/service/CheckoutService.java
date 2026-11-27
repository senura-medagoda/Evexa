package com.evexa.service;

import com.evexa.dto.request.CheckoutRequest;
import com.evexa.dto.response.CheckoutResponse;
import com.evexa.exception.BusinessRuleException;
import com.evexa.exception.ResourceNotFoundException;
import com.evexa.model.Booking;
import com.evexa.model.Payment;
import com.evexa.model.User;
import com.evexa.model.enums.BookingStatus;
import com.evexa.model.enums.EventStatus;
import com.evexa.model.enums.PaymentStatus;
import com.evexa.payment.PayHereProperties;
import com.evexa.payment.PayHereSigner;
import com.evexa.repository.BookingRepository;
import com.evexa.repository.EventSeatRepository;
import com.evexa.repository.PaymentRepository;
import com.evexa.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.RoundingMode;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Step 1 of paying: create (or reuse) a PENDING payment and return the signed form the browser
 * must POST to PayHere. Nothing is confirmed here; only the webhook confirms.
 */
@Service
@RequiredArgsConstructor
public class CheckoutService {

    private static final SecureRandom RANDOM = new SecureRandom();

    private final BookingRepository bookingRepository;
    private final EventSeatRepository eventSeatRepository;
    private final PaymentRepository paymentRepository;
    private final UserRepository userRepository;
    private final PayHereProperties properties;
    private final Clock clock;

    @Transactional
    public CheckoutResponse checkout(Long customerId, Long bookingId, CheckoutRequest request) {
        // Row lock: two simultaneous checkouts of the same booking take turns.
        Booking booking = bookingRepository.findOwnedForUpdate(bookingId, customerId)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found with id " + bookingId));
        Instant now = Instant.now(clock);

        if (booking.getStatus() == BookingStatus.CONFIRMED) {
            throw new BusinessRuleException("This booking is already paid.");
        }
        if (booking.getStatus() != BookingStatus.PENDING || !booking.getExpiresAt().isAfter(now)) {
            throw new BusinessRuleException("This booking has expired. Please choose your seats again.");
        }
        if (booking.getEvent().getStatus() != EventStatus.PUBLISHED) {
            throw new BusinessRuleException("This event is no longer on sale.");
        }

        Payment payment = paymentRepository.findFirstByBookingIdAndStatus(bookingId, PaymentStatus.PENDING)
                .orElseGet(() -> startNewPayment(booking, now));

        User customer = userRepository.findById(customerId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id " + customerId));
        return buildResponse(booking, payment, customer, request);
    }

    private Payment startNewPayment(Booking booking, Instant now) {
        if (paymentRepository.countByBookingId(booking.getId()) >= properties.maxPaymentAttempts()) {
            throw new BusinessRuleException("Too many payment attempts for this booking. Please book again.");
        }
        // The customer needs time on PayHere's page, so make sure the hold outlasts the checkout window.
        Instant until = now.plus(properties.checkoutWindow());
        if (until.isAfter(booking.getExpiresAt())) {
            eventSeatRepository.extendHold(booking.getId(), until, now);
            booking.setExpiresAt(until);
        }
        return paymentRepository.save(Payment.builder()
                .bookingId(booking.getId())
                .orderId(newOrderId(booking.getId()))
                .amount(booking.getTotalAmount())
                .currency(properties.currency())
                .status(PaymentStatus.PENDING)
                .build());
    }

    private CheckoutResponse buildResponse(Booking booking, Payment payment, User customer,
                                           CheckoutRequest request) {
        String amount = payment.getAmount().setScale(2, RoundingMode.HALF_UP).toPlainString();
        String hash = PayHereSigner.checkoutHash(properties.merchantId(), payment.getOrderId(),
                payment.getAmount(), payment.getCurrency(), properties.merchantSecret());

        String name = customer.getFullName().trim();
        int space = name.indexOf(' ');
        String firstName = space < 0 ? name : name.substring(0, space);
        String lastName = space < 0 ? "-" : name.substring(space + 1).trim();

        Map<String, String> fields = new LinkedHashMap<>();
        fields.put("merchant_id", properties.merchantId());
        fields.put("return_url", properties.returnUrl());
        fields.put("cancel_url", properties.cancelUrl());
        fields.put("notify_url", properties.notifyUrl());
        fields.put("first_name", firstName);
        fields.put("last_name", lastName);
        fields.put("email", customer.getEmail());
        fields.put("phone", request.phone().trim());
        fields.put("address", request.address().trim());
        fields.put("city", request.city().trim());
        fields.put("country", "Sri Lanka");
        fields.put("order_id", payment.getOrderId());
        fields.put("items", "Evexa tickets: " + sanitize(booking.getEvent().getTitle()));
        fields.put("currency", payment.getCurrency());
        fields.put("amount", amount);
        fields.put("custom_1", String.valueOf(booking.getId()));
        fields.put("hash", hash);

        return new CheckoutResponse(properties.checkoutUrl(), "POST", payment.getOrderId(), amount,
                payment.getCurrency(), booking.getExpiresAt(), fields);
    }

    private static String newOrderId(Long bookingId) {
        byte[] bytes = new byte[5];
        RANDOM.nextBytes(bytes);
        return "EVX-" + bookingId + "-" + HexFormat.of().formatHex(bytes);
    }

    /** Keep letters, digits and basic punctuation only; gateways dislike emoji and markup. */
    private static String sanitize(String title) {
        String cleaned = title.replaceAll("[^\\p{L}\\p{N} .,&'-]", "").trim();
        return cleaned.length() > 60 ? cleaned.substring(0, 60) : cleaned;
    }
}