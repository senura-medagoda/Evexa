package com.evexa.model;

import com.evexa.model.enums.PaymentStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "payments")
@Getter
@Setter
@Builder
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class Payment extends BaseEntity {

    @Column(name = "booking_id", nullable = false, updatable = false)
    private Long bookingId;

    /** Our id for this attempt; sent to PayHere as order_id and echoed back in the webhook. */
    @Column(name = "order_id", nullable = false, updatable = false, length = 40)
    private String orderId;

    @Column(name = "amount", nullable = false, updatable = false, precision = 10, scale = 2)
    private BigDecimal amount;

    @Column(name = "currency", nullable = false, updatable = false, length = 3)
    private String currency;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private PaymentStatus status;

    /** PayHere's own payment_id, needed later to refund. */
    @Column(name = "gateway_reference", length = 100)
    private String gatewayReference;

    @Column(name = "failure_reason", length = 255)
    private String failureReason;

    @Column(name = "refund_reference", length = 100)
    private String refundReference;

    @Column(name = "refund_attempts", nullable = false)
    private int refundAttempts;

    @Column(name = "refunded_at")
    private Instant refundedAt;
}