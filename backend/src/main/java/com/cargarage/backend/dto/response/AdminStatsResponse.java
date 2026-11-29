package com.cargarage.backend.dto.response;

import com.cargarage.backend.entity.enums.AppointmentStatus;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

// The numbers on the staff dashboard
public record AdminStatsResponse(
        long customers,
        long repeatCustomers,
        long cars,
        Map<AppointmentStatus, Long> bookingsByStatus,  // every status, 0 when it has no bookings
        long upcomingThisWeek,                           // pending or accepted, today and the next 6 days
        BigDecimal totalRevenue,                         // all the money received
        List<MonthRevenue> revenueByMonth,               // the last 6 months, oldest first, empty months included
        List<TopService> topServices                     // the most-booked services in completed visits
) {

    // month is "2026-11"; payments is how many were received that month
    public record MonthRevenue(String month, long payments, BigDecimal revenue) {
    }

    public record TopService(Long serviceId, String name, long bookings, BigDecimal revenue) {
    }
}
