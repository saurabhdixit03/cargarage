package com.cargarage.backend.dto.response;

import com.cargarage.backend.entity.Customer;
import com.cargarage.backend.entity.enums.CustomerType;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

// One customer as the staff see them: profile, cars and a summary of their visits. No password hash.
public record AdminCustomerResponse(
        Long id,
        String name,
        String email,
        String mobile,
        CustomerType customerType,
        LocalDate memberSince,
        List<CarResponse> cars,
        long bookings,          // every booking, in any status
        long completedVisits,
        BigDecimal totalSpent,  // the totals of completed bookings added up
        LocalDate lastVisit     // null until the first completed visit
) {

    public static AdminCustomerResponse from(Customer customer, List<CarResponse> cars, long bookings,
                                             long completedVisits, BigDecimal totalSpent, LocalDate lastVisit) {
        return new AdminCustomerResponse(
                customer.getId(),
                customer.getName(),
                customer.getEmail(),
                customer.getMobile(),
                customer.getCustomerType(),
                customer.getCreatedAt().toLocalDate(),
                cars,
                bookings,
                completedVisits,
                totalSpent,
                lastVisit);
    }
}
