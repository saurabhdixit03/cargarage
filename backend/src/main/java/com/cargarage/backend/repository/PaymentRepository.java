package com.cargarage.backend.repository;

import com.cargarage.backend.entity.Payment;
import com.cargarage.backend.entity.enums.PaymentMethod;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public interface PaymentRepository extends JpaRepository<Payment, Long> {

    // All the money received and kept (refunded payments don't count); null when there is none yet
    @Query("select sum(p.amount) from Payment p where p.refundedAt is null")
    BigDecimal totalReceived();

    // Payments and the money received per calendar month, from the given time on, refunds left out
    @Query("""
            select year(p.paidAt) as yearNumber, month(p.paidAt) as monthNumber,
                   count(p) as payments, sum(p.amount) as revenue
            from Payment p
            where p.paidAt >= :from and p.refundedAt is null
            group by year(p.paidAt), month(p.paidAt)""")
    List<MonthTotals> receivedPerMonth(@Param("from") LocalDateTime from);

    // A booking's payments of one kind that haven't been given back yet
    List<Payment> findByAppointmentIdAndMethodAndRefundedAtIsNull(Long appointmentId, PaymentMethod method);

    boolean existsByGatewayPaymentId(String gatewayPaymentId);

    // One row of the query above, filled in by matching the getter names to the "as" aliases
    interface MonthTotals {
        Integer getYearNumber();
        Integer getMonthNumber();
        Long getPayments();
        BigDecimal getRevenue();
    }
}
