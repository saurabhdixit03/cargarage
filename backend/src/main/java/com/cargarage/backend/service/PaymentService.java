package com.cargarage.backend.service;

import com.cargarage.backend.dto.response.AdminAppointmentResponse;
import com.cargarage.backend.entity.Appointment;
import com.cargarage.backend.entity.Payment;
import com.cargarage.backend.entity.enums.AppointmentStatus;
import com.cargarage.backend.entity.enums.PaymentMethod;
import com.cargarage.backend.exception.BusinessRuleException;
import com.cargarage.backend.exception.ResourceNotFoundException;
import com.cargarage.backend.repository.AppointmentRepository;
import com.cargarage.backend.repository.PaymentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.EnumSet;
import java.util.Set;

// Money received for bookings
@Service
@RequiredArgsConstructor
public class PaymentService {

    // The studio takes money only for work it has agreed to do: before the job or after it
    private static final Set<AppointmentStatus> PAYABLE = EnumSet.of(AppointmentStatus.ACCEPTED,
            AppointmentStatus.COMPLETED);

    private final AppointmentRepository appointmentRepository;
    private final PaymentRepository paymentRepository;
    private final Clock clock;

    // Staff record that the customer paid the whole balance at the studio. The server works out the
    // amount itself, so a booking can't be paid twice or for more than it costs.
    @Transactional
    public AdminAppointmentResponse recordStudioPayment(Long appointmentId, PaymentMethod method) {
        // Locked read: two staff members clicking at the same moment can't both record the balance
        Appointment appointment = appointmentRepository.findLockedById(appointmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Appointment " + appointmentId + " not found"));
        if (!PAYABLE.contains(appointment.getStatus())) {
            throw new BusinessRuleException("Only accepted or completed bookings can be paid (this one is "
                    + appointment.getStatus().name().toLowerCase() + ")");
        }
        BigDecimal balance = appointment.balanceDue();
        if (balance.signum() == 0) {
            throw new BusinessRuleException("This booking is already paid in full");
        }

        Payment payment = new Payment();
        payment.setAppointment(appointment);
        payment.setAmount(balance);
        payment.setMethod(method);
        payment.setPaidAt(LocalDateTime.now(clock));
        paymentRepository.save(payment);

        appointment.setAmountPaid(appointment.getAmountPaid().add(balance));
        return AdminAppointmentResponse.from(appointment);
    }
}
