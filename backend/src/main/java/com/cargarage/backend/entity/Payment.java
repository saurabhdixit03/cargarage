package com.cargarage.backend.entity;

import com.cargarage.backend.entity.enums.PaymentMethod;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.time.LocalDateTime;

// One payment towards a booking. A booking can have several, for example a deposit and the balance.
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(
        name = "payments",
        indexes = {
                @Index(name = "idx_payments_appointment", columnList = "appointment_id"),
                @Index(name = "idx_payments_paid_at", columnList = "paid_at")
        }
)
public class Payment extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "appointment_id", nullable = false,
            foreignKey = @ForeignKey(name = "fk_payments_appointment"))
    private Appointment appointment;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal amount;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 20)
    private PaymentMethod method;

    // When the money was received. Revenue per month is counted by this date.
    @Column(name = "paid_at", nullable = false)
    private LocalDateTime paidAt;

    // ONLINE payments only: the payment gateway's id for the payment (unique in the table)
    @Column(name = "gateway_payment_id", length = 40)
    private String gatewayPaymentId;

    // ONLINE payments only: the gateway's id for the refund, once the money was given back
    @Column(name = "gateway_refund_id", length = 40)
    private String gatewayRefundId;

    // When the money was given back. Refunded payments don't count as revenue.
    @Column(name = "refunded_at")
    private LocalDateTime refundedAt;
}
