package com.cargarage.backend.dto.response;

import com.cargarage.backend.entity.Appointment;
import com.cargarage.backend.entity.AppointmentItem;
import com.cargarage.backend.entity.enums.AppointmentStatus;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record AppointmentResponse(
        Long id,
        LocalDate appointmentDate,
        AppointmentStatus status,
        CarResponse car,
        List<Item> items,
        BigDecimal subtotal,
        String discountName,
        BigDecimal discountAmount,
        BigDecimal totalAmount,
        BigDecimal amountPaid,      // money received so far
        BigDecimal balanceDue,      // what is still to pay
        BigDecimal depositAmount,   // paid online to confirm the booking; 0 when none is asked for
        BigDecimal depositDue,      // what is still missing from the deposit
        BigDecimal amountRefunded   // money given back
) {

    // One booked service, with the price that applied when it was booked
    public record Item(Long serviceId, String serviceName, BigDecimal price) {

        static Item from(AppointmentItem item) {
            return new Item(item.getService().getId(), item.getService().getName(), item.getPrice());
        }
    }

    public static AppointmentResponse from(Appointment appointment) {
        BigDecimal subtotal = subtotalOf(appointment);
        return new AppointmentResponse(
                appointment.getId(),
                appointment.getAppointmentDate(),
                appointment.getStatus(),
                CarResponse.from(appointment.getCar()),
                appointment.getItems().stream().map(Item::from).toList(),
                subtotal,
                discountNameOf(appointment),
                subtotal.subtract(appointment.getTotalAmount()),
                appointment.getTotalAmount(),
                appointment.getAmountPaid(),
                appointment.balanceDue(),
                appointment.getDepositAmount(),
                appointment.depositDue(),
                appointment.getAmountRefunded());
    }

    // Not stored in the database: it can always be worked out from the booked item prices
    static BigDecimal subtotalOf(Appointment appointment) {
        return appointment.getItems().stream()
                .map(AppointmentItem::getPrice)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    static String discountNameOf(Appointment appointment) {
        return appointment.getDiscount() == null ? null : appointment.getDiscount().getName();
    }
}