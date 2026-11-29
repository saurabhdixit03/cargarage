package com.cargarage.backend.service;

import com.cargarage.backend.dto.request.ConfirmDepositRequest;
import com.cargarage.backend.dto.response.AdminAppointmentResponse;
import com.cargarage.backend.dto.response.AppointmentResponse;
import com.cargarage.backend.dto.response.DepositOrderResponse;
import com.cargarage.backend.entity.Appointment;
import com.cargarage.backend.entity.Customer;
import com.cargarage.backend.entity.Payment;
import com.cargarage.backend.entity.enums.AppointmentStatus;
import com.cargarage.backend.entity.enums.PaymentMethod;
import com.cargarage.backend.exception.BusinessRuleException;
import com.cargarage.backend.exception.ResourceNotFoundException;
import com.cargarage.backend.gateway.PaymentGateway;
import com.cargarage.backend.repository.AppointmentRepository;
import com.cargarage.backend.repository.PaymentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.EnumSet;
import java.util.Set;

// Money received for bookings: deposits paid online, payments taken at the studio, and refunds
@Service
@RequiredArgsConstructor
public class PaymentService {

    // The deposit is this share of the total, rounded up to a whole STEP
    static final BigDecimal DEPOSIT_SHARE = new BigDecimal("0.20");
    static final BigDecimal DEPOSIT_STEP = new BigDecimal("100");

    // The studio takes money only for work it has agreed to do: before the job or after it
    private static final Set<AppointmentStatus> PAYABLE = EnumSet.of(AppointmentStatus.ACCEPTED,
            AppointmentStatus.COMPLETED);

    // A deposit can be paid while the booking is still open
    private static final Set<AppointmentStatus> OPEN = EnumSet.of(AppointmentStatus.PENDING,
            AppointmentStatus.ACCEPTED);

    private final AppointmentRepository appointmentRepository;
    private final PaymentRepository paymentRepository;
    private final PaymentGateway paymentGateway;
    private final Clock clock;

    // 20% of the total, rounded up to the next 100 (24999 -> 5000), and never more than the total.
    // Without payment keys (on a developer's machine) online payments are off, so no deposit is asked for.
    public BigDecimal depositFor(BigDecimal total) {
        if (!paymentGateway.isConfigured() || total.signum() <= 0) {
            return BigDecimal.ZERO;
        }
        BigDecimal steps = total.multiply(DEPOSIT_SHARE).divide(DEPOSIT_STEP, 0, RoundingMode.CEILING);
        return steps.multiply(DEPOSIT_STEP).min(total).setScale(2, RoundingMode.UNNECESSARY);
    }

    // Step 1 of paying a deposit: the gateway order the browser's payment window is opened with.
    // A second click reuses the first order, so one deposit can't be paid twice.
    @Transactional
    public DepositOrderResponse createDepositOrder(Long customerId, Long appointmentId) {
        requireOnlinePayments();
        Appointment appointment = findMyAppointmentForUpdate(customerId, appointmentId);
        if (!OPEN.contains(appointment.getStatus())) {
            throw new BusinessRuleException("A " + appointment.getStatus().name().toLowerCase()
                    + " booking can't be paid");
        }
        if (appointment.depositDue().signum() == 0) {
            throw new BusinessRuleException("This booking has no deposit to pay");
        }
        if (appointment.getDepositOrderId() == null) {
            appointment.setDepositOrderId(paymentGateway.createOrder(
                    inPaise(appointment.getDepositAmount()), "booking-" + appointment.getId()));
        }

        Customer customer = appointment.getCustomer();
        return new DepositOrderResponse(paymentGateway.publicKey(), appointment.getDepositOrderId(),
                inPaise(appointment.getDepositAmount()), "INR",
                customer.getName(), customer.getEmail(), customer.getMobile());
    }

    // Step 2: the browser reports a successful payment. It's recorded only if the order is the one this
    // booking asked for and the gateway's signature checks out, so a made-up "success" changes nothing.
    @Transactional
    public AppointmentResponse confirmDeposit(Long customerId, Long appointmentId, ConfirmDepositRequest request) {
        requireOnlinePayments();
        Appointment appointment = findMyAppointmentForUpdate(customerId, appointmentId);
        if (!request.orderId().equals(appointment.getDepositOrderId())
                || !paymentGateway.isAuthentic(request.orderId(), request.paymentId(), request.signature())) {
            throw new BusinessRuleException("This payment couldn't be confirmed");
        }
        // The page sent the same confirmation twice: it's recorded already
        if (paymentRepository.existsByGatewayPaymentId(request.paymentId())) {
            return AppointmentResponse.from(appointment);
        }

        Payment payment = addPayment(appointment, appointment.getDepositAmount(), PaymentMethod.ONLINE);
        payment.setGatewayPaymentId(request.paymentId());
        paymentRepository.save(payment);

        // Paid while the booking was being rejected or cancelled: give the money straight back
        if (!OPEN.contains(appointment.getStatus())) {
            refundOnlinePayments(appointment);
        }
        return AppointmentResponse.from(appointment);
    }

    // Staff record that the customer paid the whole balance at the studio. The server works out the
    // amount itself, so a booking can't be paid twice or for more than it costs.
    @Transactional
    public AdminAppointmentResponse recordStudioPayment(Long appointmentId, PaymentMethod method) {
        if (method == PaymentMethod.ONLINE) {
            throw new BusinessRuleException("Online payments are made by the customer, not recorded by staff");
        }
        // Locked read: two staff members clicking at the same moment can't both record the balance
        Appointment appointment = appointmentRepository.findLockedById(appointmentId)
                .orElseThrow(() -> notFound(appointmentId));
        if (!PAYABLE.contains(appointment.getStatus())) {
            throw new BusinessRuleException("Only accepted or completed bookings can be paid (this one is "
                    + appointment.getStatus().name().toLowerCase() + ")");
        }
        BigDecimal balance = appointment.balanceDue();
        if (balance.signum() == 0) {
            throw new BusinessRuleException("This booking is already paid in full");
        }

        paymentRepository.save(addPayment(appointment, balance, method));
        return AdminAppointmentResponse.from(appointment);
    }

    // Gives back every online payment of this booking that hasn't been refunded yet. Called when a booking
    // is rejected or cancelled, inside that change's transaction: if the gateway refuses, nothing changes.
    // Money taken at the studio is handed back at the studio, so it isn't touched here.
    @Transactional
    public void refundOnlinePayments(Appointment appointment) {
        for (Payment payment : paymentRepository.findByAppointmentIdAndMethodAndRefundedAtIsNull(
                appointment.getId(), PaymentMethod.ONLINE)) {
            payment.setGatewayRefundId(paymentGateway.refund(payment.getGatewayPaymentId(), inPaise(payment.getAmount())));
            payment.setRefundedAt(LocalDateTime.now(clock));
            appointment.setAmountPaid(appointment.getAmountPaid().subtract(payment.getAmount()));
            appointment.setAmountRefunded(appointment.getAmountRefunded().add(payment.getAmount()));
        }
    }

    // A new payment towards the booking; the booking's paid total goes up with it
    private Payment addPayment(Appointment appointment, BigDecimal amount, PaymentMethod method) {
        Payment payment = new Payment();
        payment.setAppointment(appointment);
        payment.setAmount(amount);
        payment.setMethod(method);
        payment.setPaidAt(LocalDateTime.now(clock));
        appointment.setAmountPaid(appointment.getAmountPaid().add(amount));
        return payment;
    }

    private void requireOnlinePayments() {
        if (!paymentGateway.isConfigured()) {
            throw new BusinessRuleException("Online payments aren't available right now");
        }
    }

    // Locked, and only this customer's own booking (another customer's id gives 404, as everywhere else)
    private Appointment findMyAppointmentForUpdate(Long customerId, Long appointmentId) {
        return appointmentRepository.findLockedByIdAndCustomerId(appointmentId, customerId)
                .orElseThrow(() -> notFound(appointmentId));
    }

    // The gateway counts money in paise: 5000.00 -> 500000
    private static long inPaise(BigDecimal rupees) {
        return rupees.movePointRight(2).longValueExact();
    }

    private static ResourceNotFoundException notFound(Long appointmentId) {
        return new ResourceNotFoundException("Appointment " + appointmentId + " not found");
    }
}
