package com.cargarage.backend.service;

import com.cargarage.backend.dto.response.AdminStatsResponse;
import com.cargarage.backend.entity.enums.AppointmentStatus;
import com.cargarage.backend.repository.AppointmentRepository;
import com.cargarage.backend.repository.CarRepository;
import com.cargarage.backend.repository.CustomerRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminStatsServiceTest {

    private static final ZoneId IST = ZoneId.of("Asia/Kolkata");
    private static final LocalDate TODAY = LocalDate.of(2026, 11, 29);

    @Mock
    private CustomerRepository customerRepository;

    @Mock
    private CarRepository carRepository;

    @Mock
    private AppointmentRepository appointmentRepository;

    private AdminStatsService service;

    @BeforeEach
    void setUp() {
        Clock fixedClock = Clock.fixed(TODAY.atTime(10, 0).atZone(IST).toInstant(), IST);
        service = new AdminStatsService(customerRepository, carRepository, appointmentRepository, fixedClock);
    }

    @Test
    @DisplayName("Revenue covers the last 6 months, oldest first, and months without visits show 0")
    void revenueByMonthFillsEmptyMonths() {
        when(appointmentRepository.completedRevenuePerMonth(LocalDate.of(2026, 6, 1)))
                .thenReturn(List.of(monthTotals(2026, 9, 2, "27498.00"), monthTotals(2026, 11, 1, "24999.00")));

        AdminStatsResponse stats = service.stats();

        assertThat(stats.revenueByMonth())
                .extracting(AdminStatsResponse.MonthRevenue::month)
                .containsExactly("2026-06", "2026-07", "2026-08", "2026-09", "2026-10", "2026-11");
        assertThat(stats.revenueByMonth().get(0).revenue()).isEqualByComparingTo("0");
        assertThat(stats.revenueByMonth().get(3).visits()).isEqualTo(2);
        assertThat(stats.revenueByMonth().get(3).revenue()).isEqualByComparingTo("27498.00");
        assertThat(stats.revenueByMonth().get(5).revenue()).isEqualByComparingTo("24999.00");
    }

    @Test
    @DisplayName("Every booking status is listed, with 0 for statuses that have no bookings yet")
    void everyStatusIsListed() {
        when(appointmentRepository.countPerStatus()).thenReturn(List.of(statusCount(AppointmentStatus.PENDING, 3)));

        AdminStatsResponse stats = service.stats();

        assertThat(stats.bookingsByStatus())
                .hasSize(AppointmentStatus.values().length)
                .containsEntry(AppointmentStatus.PENDING, 3L)
                .containsEntry(AppointmentStatus.COMPLETED, 0L);
        // With no completed visits the database's SUM is null; the response says 0 instead
        assertThat(stats.totalRevenue()).isEqualByComparingTo("0");
    }

    private static AppointmentRepository.MonthTotals monthTotals(int year, int month, long visits, String revenue) {
        return new AppointmentRepository.MonthTotals() {
            public Integer getYearNumber() {
                return year;
            }

            public Integer getMonthNumber() {
                return month;
            }

            public Long getVisits() {
                return visits;
            }

            public BigDecimal getRevenue() {
                return new BigDecimal(revenue);
            }
        };
    }

    private static AppointmentRepository.StatusCount statusCount(AppointmentStatus status, long bookings) {
        return new AppointmentRepository.StatusCount() {
            public AppointmentStatus getStatus() {
                return status;
            }

            public Long getBookings() {
                return bookings;
            }
        };
    }
}
