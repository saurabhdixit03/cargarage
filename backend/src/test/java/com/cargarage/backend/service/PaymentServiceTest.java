package com.cargarage.backend.service;

import com.cargarage.backend.dto.request.ConfirmDepositRequest;
import com.cargarage.backend.dto.response.DepositOrderResponse;
import com.cargarage.backend.entity.Appointment;
import com.cargarage.backend.entity.Car;
import com.cargarage.backend.entity.Customer;
import com.cargarage.backend.entity.Payment;
import com.cargarage.backend.entity.enums.AppointmentStatus;
import com.cargarage.backend.entity.enums.CustomerType;
import com.cargarage.backend.entity.enums.PaymentMethod;
import com.cargarage.backend.exception.BusinessRuleException;
import com.cargarage.backend.gateway.PaymentGateway;
import com.cargarage.backend.repository.AppointmentRepository;
import com.cargarage.backend.repository.PaymentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PaymentServiceTest {

    private static final ZoneId IST = ZoneId.of("Asia/Kolkata");
    private static final LocalDateTime NOW = LocalDate.of(2026, 12, 1).atTime(17, 30);
    private static final Long CUSTOMER_ID = 7L;

    @Mock
    private AppointmentRepository appointmentRepository;

    @Mock
    private PaymentRepository paymentRepository;

    @Mock
    private PaymentGateway paymentGateway;

    private PaymentService service;

    @BeforeEach
    void setUp() {
        Clock fixedClock = Clock.fixed(NOW.atZone(IST).toInstant(), IST);
        service = new PaymentService(appointmentRepository, paymentRepository, paymentGateway, fixedClock);
    }

    // ---------- Deposits ----------

    @ParameterizedTest(name = "a total of {0} asks for a deposit of {1}")
    @CsvSource({"24999.00, 5000.00", "699.00, 200.00", "17500.00, 3500.00", "50.00, 50.00", "0.00, 0"})
    void depositIsTwentyPercentRoundedUpToAHundred(String total, String deposit) {
        when(paymentGateway.isConfigured()).thenReturn(true);

        assertThat(service.depositFor(new BigDecimal(total))).isEqualByComparingTo(deposit);
    }

    @Test
    @DisplayName("Without payment keys no deposit is asked for")
    void noDepositWithoutPaymentKeys() {
        when(paymentGateway.isConfigured()).thenReturn(false);

        assertThat(service.depositFor(new BigDecimal("24999.00"))).isEqualByComparingTo("0");
    }

    @Test
    @DisplayName("The first 'Pay' creates a gateway order for the deposit in paise and keeps its id")
    void firstPayCreatesAnOrder() {
        Appointment appointment = givenMyAppointment(AppointmentStatus.PENDING, "24999.00", "5000.00");
        when(paymentGateway.isConfigured()).thenReturn(true);
        when(paymentGateway.createOrder(eq(500000L), anyString())).thenReturn("order_A");
        when(paymentGateway.publicKey()).thenReturn("rzp_test_key");

        DepositOrderResponse order = service.createDepositOrder(CUSTOMER_ID, 1L);

        assertThat(order.orderId()).isEqualTo("order_A");
        assertThat(order.amount()).isEqualTo(500000L);
        assertThat(order.keyId()).isEqualTo("rzp_test_key");
        assertThat(appointment.getDepositOrderId()).isEqualTo("order_A");
    }

    @Test
    @DisplayName("Paying again reuses the same order, so one deposit can't be paid twice")
    void payAgainReusesTheOrder() {
        Appointment appointment = givenMyAppointment(AppointmentStatus.PENDING, "24999.00", "5000.00");
        appointment.setDepositOrderId("order_A");
        when(paymentGateway.isConfigured()).thenReturn(true);

        assertThat(service.createDepositOrder(CUSTOMER_ID, 1L).orderId()).isEqualTo("order_A");
        verify(paymentGateway, never()).createOrder(anyLong(), anyString());
    }

    @Test
    @DisplayName("A deposit that is already paid can't be paid again")
    void paidDepositIsRefused() {
        Appointment appointment = givenMyAppointment(AppointmentStatus.PENDING, "24999.00", "5000.00");
        appointment.setAmountPaid(new BigDecimal("5000.00"));
        when(paymentGateway.isConfigured()).thenReturn(true);

        assertThatThrownBy(() -> service.createDepositOrder(CUSTOMER_ID, 1L))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage("This booking has no deposit to pay");
    }

    @Test
    @DisplayName("A confirmed payment with a genuine signature is recorded as the online deposit")
    void genuinePaymentIsRecorded() {
        Appointment appointment = givenMyAppointment(AppointmentStatus.PENDING, "24999.00", "5000.00");
        appointment.setDepositOrderId("order_A");
        when(paymentGateway.isConfigured()).thenReturn(true);
        when(paymentGateway.isAuthentic("order_A", "pay_1", "good")).thenReturn(true);

        service.confirmDeposit(CUSTOMER_ID, 1L, new ConfirmDepositRequest("order_A", "pay_1", "good"));

        ArgumentCaptor<Payment> saved = ArgumentCaptor.forClass(Payment.class);
        verify(paymentRepository).save(saved.capture());
        assertThat(saved.getValue().getMethod()).isEqualTo(PaymentMethod.ONLINE);
        assertThat(saved.getValue().getAmount()).isEqualByComparingTo("5000.00");
        assertThat(saved.getValue().getGatewayPaymentId()).isEqualTo("pay_1");
        assertThat(appointment.depositDue()).isEqualByComparingTo("0");
        assertThat(appointment.balanceDue()).isEqualByComparingTo("19999.00");
    }

    @Test
    @DisplayName("A made-up signature, or another booking's order, records nothing")
    void forgedPaymentIsRefused() {
        Appointment appointment = givenMyAppointment(AppointmentStatus.PENDING, "24999.00", "5000.00");
        appointment.setDepositOrderId("order_A");
        when(paymentGateway.isConfigured()).thenReturn(true);
        when(paymentGateway.isAuthentic("order_A", "pay_1", "made-up")).thenReturn(false);

        assertThatThrownBy(() -> service.confirmDeposit(CUSTOMER_ID, 1L,
                new ConfirmDepositRequest("order_A", "pay_1", "made-up")))
                .isInstanceOf(BusinessRuleException.class);
        assertThatThrownBy(() -> service.confirmDeposit(CUSTOMER_ID, 1L,
                new ConfirmDepositRequest("order_OTHER", "pay_1", "good")))
                .isInstanceOf(BusinessRuleException.class);
        verify(paymentRepository, never()).save(any());
        assertThat(appointment.getAmountPaid()).isEqualByComparingTo("0");
    }

    @Test
    @DisplayName("The same confirmation sent twice is recorded once")
    void confirmationIsRecordedOnce() {
        Appointment appointment = givenMyAppointment(AppointmentStatus.PENDING, "24999.00", "5000.00");
        appointment.setDepositOrderId("order_A");
        when(paymentGateway.isConfigured()).thenReturn(true);
        when(paymentGateway.isAuthentic("order_A", "pay_1", "good")).thenReturn(true);
        when(paymentRepository.existsByGatewayPaymentId("pay_1")).thenReturn(true);

        service.confirmDeposit(CUSTOMER_ID, 1L, new ConfirmDepositRequest("order_A", "pay_1", "good"));

        verify(paymentRepository, never()).save(any());
    }

    @Test
    @DisplayName("Refunding gives back each online payment and moves the money from paid to refunded")
    void refundGivesTheDepositBack() {
        Appointment appointment = givenAppointment(AppointmentStatus.PENDING, "24999.00");
        appointment.setAmountPaid(new BigDecimal("5000.00"));
        Payment deposit = new Payment();
        deposit.setAppointment(appointment);
        deposit.setAmount(new BigDecimal("5000.00"));
        deposit.setMethod(PaymentMethod.ONLINE);
        deposit.setGatewayPaymentId("pay_1");
        when(paymentRepository.findByAppointmentIdAndMethodAndRefundedAtIsNull(any(), eq(PaymentMethod.ONLINE)))
                .thenReturn(List.of(deposit));
        when(paymentGateway.refund("pay_1", 500000L)).thenReturn("rfnd_1");

        service.refundOnlinePayments(appointment);

        assertThat(deposit.getGatewayRefundId()).isEqualTo("rfnd_1");
        assertThat(deposit.getRefundedAt()).isEqualTo(NOW);
        assertThat(appointment.getAmountPaid()).isEqualByComparingTo("0");
        assertThat(appointment.getAmountRefunded()).isEqualByComparingTo("5000.00");
    }

    // ---------- Payments taken at the studio ----------

    @Test
    @DisplayName("Paying at the studio records the whole balance and the booking becomes fully paid")
    void recordsTheWholeBalance() {
        Appointment appointment = givenStudioAppointment(AppointmentStatus.COMPLETED, "2500.00");

        service.recordStudioPayment(1L, PaymentMethod.UPI);

        ArgumentCaptor<Payment> saved = ArgumentCaptor.forClass(Payment.class);
        verify(paymentRepository).save(saved.capture());
        assertThat(saved.getValue().getAmount()).isEqualByComparingTo("2500.00");
        assertThat(saved.getValue().getMethod()).isEqualTo(PaymentMethod.UPI);
        assertThat(saved.getValue().getPaidAt()).isEqualTo(NOW);
        assertThat(appointment.getAmountPaid()).isEqualByComparingTo("2500.00");
        assertThat(appointment.balanceDue()).isEqualByComparingTo("0");
    }

    @Test
    @DisplayName("When part is already paid, only what is left is recorded")
    void recordsOnlyWhatIsLeft() {
        Appointment appointment = givenStudioAppointment(AppointmentStatus.ACCEPTED, "2500.00");
        appointment.setAmountPaid(new BigDecimal("500.00"));

        service.recordStudioPayment(1L, PaymentMethod.CASH);

        ArgumentCaptor<Payment> saved = ArgumentCaptor.forClass(Payment.class);
        verify(paymentRepository).save(saved.capture());
        assertThat(saved.getValue().getAmount()).isEqualByComparingTo("2000.00");
        assertThat(appointment.getAmountPaid()).isEqualByComparingTo("2500.00");
    }

    @Test
    @DisplayName("A booking that is already paid in full can't be paid again")
    void fullyPaidIsRefused() {
        Appointment appointment = givenStudioAppointment(AppointmentStatus.COMPLETED, "2500.00");
        appointment.setAmountPaid(new BigDecimal("2500.00"));

        assertThatThrownBy(() -> service.recordStudioPayment(1L, PaymentMethod.CARD))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage("This booking is already paid in full");
        verify(paymentRepository, never()).save(any());
    }

    @Test
    @DisplayName("Staff can't record a payment as made online")
    void staffCantRecordOnline() {
        assertThatThrownBy(() -> service.recordStudioPayment(1L, PaymentMethod.ONLINE))
                .isInstanceOf(BusinessRuleException.class);
        verify(paymentRepository, never()).save(any());
    }

    // Runs once for every status except ACCEPTED and COMPLETED
    @ParameterizedTest(name = "a {0} booking can't be paid at the studio")
    @EnumSource(value = AppointmentStatus.class, names = {"ACCEPTED", "COMPLETED"}, mode = EnumSource.Mode.EXCLUDE)
    void onlyAcceptedOrCompletedCanBePaid(AppointmentStatus status) {
        Appointment appointment = givenStudioAppointment(status, "2500.00");

        assertThatThrownBy(() -> service.recordStudioPayment(1L, PaymentMethod.CASH))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("Only accepted or completed bookings can be paid");
        verify(paymentRepository, never()).save(any());
        assertThat(appointment.getAmountPaid()).isEqualByComparingTo("0");
    }

    // A booking as the staff open it (any customer), returned by the mocked repository for id 1
    private Appointment givenStudioAppointment(AppointmentStatus status, String total) {
        Appointment appointment = givenAppointment(status, total);
        when(appointmentRepository.findLockedById(1L)).thenReturn(Optional.of(appointment));
        return appointment;
    }

    // A booking of customer 7 with a deposit, returned by the mocked repository for id 1
    private Appointment givenMyAppointment(AppointmentStatus status, String total, String deposit) {
        Appointment appointment = givenAppointment(status, total);
        appointment.setDepositAmount(new BigDecimal(deposit));
        when(appointmentRepository.findLockedByIdAndCustomerId(1L, CUSTOMER_ID)).thenReturn(Optional.of(appointment));
        return appointment;
    }

    private static Appointment givenAppointment(AppointmentStatus status, String total) {
        Customer customer = new Customer();
        customer.setName("Test Customer");
        customer.setEmail("test@example.com");
        customer.setMobile("9876543210");
        customer.setCustomerType(CustomerType.REGULAR);

        Car car = new Car();
        car.setMake("Hyundai");
        car.setModel("Creta");
        car.setColor("White");
        car.setLicensePlate("MH12AB1234");

        Appointment appointment = new Appointment();
        appointment.setCustomer(customer);
        appointment.setCar(car);
        appointment.setAppointmentDate(NOW.toLocalDate());
        appointment.setStatus(status);
        appointment.setTotalAmount(new BigDecimal(total));
        return appointment;
    }
}
