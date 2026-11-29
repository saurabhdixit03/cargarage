package com.cargarage.backend.service;

import com.cargarage.backend.dto.response.AdminStatsResponse;
import com.cargarage.backend.entity.enums.AppointmentStatus;
import com.cargarage.backend.entity.enums.CustomerType;
import com.cargarage.backend.repository.AppointmentRepository;
import com.cargarage.backend.repository.CarRepository;
import com.cargarage.backend.repository.CustomerRepository;
import com.cargarage.backend.repository.PaymentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

// The numbers on the staff dashboard. Every total comes from a GROUP BY, SUM or COUNT query.
// Revenue is the money actually received (payments), not the value of completed bookings.
@Service
@RequiredArgsConstructor
public class AdminStatsService {

    static final int MONTHS = 6;
    static final int TOP_SERVICES = 5;

    private final CustomerRepository customerRepository;
    private final CarRepository carRepository;
    private final AppointmentRepository appointmentRepository;
    private final PaymentRepository paymentRepository;
    private final Clock clock;

    @Transactional(readOnly = true)
    public AdminStatsResponse stats() {
        LocalDate today = LocalDate.now(clock);
        BigDecimal totalRevenue = paymentRepository.totalReceived();

        return new AdminStatsResponse(
                customerRepository.count(),
                customerRepository.countByCustomerType(CustomerType.REPEAT),
                carRepository.count(),
                bookingsByStatus(),
                appointmentRepository.countByStatusInAndAppointmentDateBetween(
                        List.of(AppointmentStatus.PENDING, AppointmentStatus.ACCEPTED), today, today.plusDays(6)),
                totalRevenue == null ? BigDecimal.ZERO : totalRevenue,
                revenueByMonth(YearMonth.from(today)),
                topServices());
    }

    // Starts every status at 0, so a status nobody has yet still appears (in the enum's order)
    private Map<AppointmentStatus, Long> bookingsByStatus() {
        Map<AppointmentStatus, Long> counts = new EnumMap<>(AppointmentStatus.class);
        for (AppointmentStatus status : AppointmentStatus.values()) {
            counts.put(status, 0L);
        }
        for (AppointmentRepository.StatusCount row : appointmentRepository.countPerStatus()) {
            counts.put(row.getStatus(), row.getBookings());
        }
        return counts;
    }

    // The query only returns months that had payments; this fills in the empty ones with 0
    private List<AdminStatsResponse.MonthRevenue> revenueByMonth(YearMonth thisMonth) {
        YearMonth firstMonth = thisMonth.minusMonths(MONTHS - 1);

        Map<YearMonth, PaymentRepository.MonthTotals> found = new HashMap<>();
        for (PaymentRepository.MonthTotals row : paymentRepository.receivedPerMonth(firstMonth.atDay(1).atStartOfDay())) {
            found.put(YearMonth.of(row.getYearNumber(), row.getMonthNumber()), row);
        }

        List<AdminStatsResponse.MonthRevenue> months = new ArrayList<>();
        for (YearMonth month = firstMonth; !month.isAfter(thisMonth); month = month.plusMonths(1)) {
            PaymentRepository.MonthTotals row = found.get(month);
            months.add(new AdminStatsResponse.MonthRevenue(
                    month.toString(),
                    row == null ? 0 : row.getPayments(),
                    row == null ? BigDecimal.ZERO : row.getRevenue()));
        }
        return months;
    }

    private List<AdminStatsResponse.TopService> topServices() {
        return appointmentRepository.topCompletedServices(PageRequest.of(0, TOP_SERVICES)).stream()
                .map(row -> new AdminStatsResponse.TopService(
                        row.getServiceId(), row.getName(), row.getBookings(), row.getRevenue()))
                .toList();
    }
}
