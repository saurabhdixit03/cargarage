package com.cargarage.backend.dto.response;

import com.cargarage.backend.entity.Appointment;
import com.cargarage.backend.entity.Customer;
import com.cargarage.backend.entity.enums.AppointmentStatus;
import com.cargarage.backend.entity.enums.CustomerType;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

// What the admin sees: the booking plus who booked it. Customers don't need this part, so they get AppointmentResponse.
public record AdminAppointmentResponse(
        Long id,
        LocalDate appointmentDate,
        AppointmentStatus status,
        CustomerSummary customer,
        CarResponse car,
        List<AppointmentResponse.Item> items,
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

    public record CustomerSummary(Long id, String name, String email, String mobile, CustomerType customerType) {

        static CustomerSummary from(Customer customer) {
            return new CustomerSummary(customer.getId(), customer.getName(), customer.getEmail(),
                    customer.getMobile(), customer.getCustomerType());
        }
    }

    public static AdminAppointmentResponse from(Appointment appointment) {
        BigDecimal subtotal = AppointmentResponse.subtotalOf(appointment);
        return new AdminAppointmentResponse(
                appointment.getId(),
                appointment.getAppointmentDate(),
                appointment.getStatus(),
                CustomerSummary.from(appointment.getCustomer()),
                CarResponse.from(appointment.getCar()),
                appointment.getItems().stream().map(AppointmentResponse.Item::from).toList(),
                subtotal,
                AppointmentResponse.discountNameOf(appointment),
                subtotal.subtract(appointment.getTotalAmount()),
                appointment.getTotalAmount(),
                appointment.getAmountPaid(),
                appointment.balanceDue(),
                appointment.getDepositAmount(),
                appointment.depositDue(),
                appointment.getAmountRefunded());
    }
}