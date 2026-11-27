package com.evexa.repository;

import com.evexa.model.Payment;
import com.evexa.model.enums.PaymentStatus;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface PaymentRepository extends JpaRepository<Payment, Long> {

    Optional<Payment> findByOrderId(String orderId);

    /**
     * Returns only the booking id (a scalar, NOT an entity). The webhook locks the booking first
     * and only then loads the payment, so it always sees fresh data after waiting for the lock.
     */
    @Query("select p.bookingId from Payment p where p.orderId = :orderId")
    Optional<Long> findBookingIdByOrderId(@Param("orderId") String orderId);

    Optional<Payment> findFirstByBookingIdAndStatus(Long bookingId, PaymentStatus status);

    long countByBookingId(Long bookingId);

    @Query("select p.id from Payment p where p.status = :status and p.refundAttempts < :maxAttempts "
            + "order by p.updatedAt")
    List<Long> findRefundableIds(@Param("status") PaymentStatus status,
                                 @Param("maxAttempts") int maxAttempts,
                                 Pageable pageable);

    /** Compare-and-set claim: only one worker can move attempts from N to N+1. Returns 1 if we won. */
    @Modifying
    @Query(value = """
            UPDATE payments
            SET refund_attempts = refund_attempts + 1, updated_at = :now
            WHERE id = :id AND status = 'REFUND_PENDING' AND refund_attempts = :expected
            """, nativeQuery = true)
    int startRefundAttempt(@Param("id") Long id, @Param("expected") int expected, @Param("now") Instant now);
}