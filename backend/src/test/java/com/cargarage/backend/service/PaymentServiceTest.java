package com.cargarage.backend.service;

import com.cargarage.backend.entity.Appointment;
import com.cargarage.backend.entity.Car;
import com.cargarage.backend.entity.Customer;
import com.cargarage.backend.entity.Payment;
import com.cargarage.backend.entity.enums.AppointmentStatus;
import com.cargarage.backend.entity.enums.CustomerType;
import com.cargarage.backend.entity.enums.PaymentMethod;
import com.cargarage.backend.exception.BusinessRuleException;
import com.cargarage.backend.repository.AppointmentRepository;
import com.cargarage.backend.repository.PaymentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PaymentServiceTest {

    private static final ZoneId IST = ZoneId.of("Asia/Kolkata");
    private static final LocalDateTime NOW = LocalDate.of(2026, 12, 1).atTime(17, 30);

    @Mock
    private AppointmentRepository appointmentRepository;

    @Mock
    private PaymentRepository paymentRepository;

    private PaymentService service;

    @BeforeEach
    void setUp() {
        Clock fixedClock = Clock.fixed(NOW.atZone(IST).toInstant(), IST);
        service = new PaymentService(appointmentRepository, paymentRepository, fixedClock);
    }

    @Test
    @DisplayName("Paying at the studio records the whole balance and the booking becomes fully paid")
    void recordsTheWholeBalance() {
        Appointment appointment = givenAppointment(AppointmentStatus.COMPLETED, "2500.00");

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
        Appointment appointment = givenAppointment(AppointmentStatus.ACCEPTED, "2500.00");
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
        Appointment appointment = givenAppointment(AppointmentStatus.COMPLETED, "2500.00");
        appointment.setAmountPaid(new BigDecimal("2500.00"));

        assertThatThrownBy(() -> service.recordStudioPayment(1L, PaymentMethod.CARD))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage("This booking is already paid in full");
        verify(paymentRepository, never()).save(any());
    }

    // Runs once for every status except ACCEPTED and COMPLETED
    @ParameterizedTest(name = "a {0} booking can't be paid")
    @EnumSource(value = AppointmentStatus.class, names = {"ACCEPTED", "COMPLETED"}, mode = EnumSource.Mode.EXCLUDE)
    void onlyAcceptedOrCompletedCanBePaid(AppointmentStatus status) {
        Appointment appointment = givenAppointment(status, "2500.00");

        assertThatThrownBy(() -> service.recordStudioPayment(1L, PaymentMethod.CASH))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("Only accepted or completed bookings can be paid");
        verify(paymentRepository, never()).save(any());
        assertThat(appointment.getAmountPaid()).isEqualByComparingTo("0");
    }

    // Builds a booking and makes the mocked repository return it for id 1
    private Appointment givenAppointment(AppointmentStatus status, String total) {
        Customer customer = new Customer();
        customer.setName("Test Customer");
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

        when(appointmentRepository.findLockedById(1L)).thenReturn(Optional.of(appointment));
        return appointment;
    }
}
