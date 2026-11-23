package com.evexa.repository;

import com.evexa.model.Payment;
import com.evexa.model.enums.PaymentStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface PaymentRepository extends JpaRepository<Payment, Long> {

    Optional<Payment> findByBookingIdAndIdempotencyKey(Long bookingId, String idempotencyKey);

    boolean existsByBookingIdAndStatus(Long bookingId, PaymentStatus status);
}