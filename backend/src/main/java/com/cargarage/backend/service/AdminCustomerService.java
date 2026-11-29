package com.cargarage.backend.service;

import com.cargarage.backend.dto.response.AdminCustomerDetailResponse;
import com.cargarage.backend.dto.response.AdminCustomerResponse;
import com.cargarage.backend.dto.response.AppointmentResponse;
import com.cargarage.backend.dto.response.CarResponse;
import com.cargarage.backend.entity.Appointment;
import com.cargarage.backend.entity.Customer;
import com.cargarage.backend.entity.enums.AppointmentStatus;
import com.cargarage.backend.exception.ResourceNotFoundException;
import com.cargarage.backend.repository.AppointmentRepository;
import com.cargarage.backend.repository.CarRepository;
import com.cargarage.backend.repository.CustomerRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

// The staff's view of customers: who they are, which cars they own and how often they visit
@Service
@RequiredArgsConstructor
public class AdminCustomerService {

    private final CustomerRepository customerRepository;
    private final CarRepository carRepository;
    private final AppointmentRepository appointmentRepository;

    // Every customer, A to Z. Four queries however many customers there are (customers, cars,
    // booking totals and visit totals), matched up here by customer id. No query per customer.
    @Transactional(readOnly = true)
    public List<AdminCustomerResponse> list() {
        Map<Long, List<CarResponse>> carsByCustomer = carRepository.findAll(Sort.by("id")).stream()
                .collect(Collectors.groupingBy(car -> car.getCustomer().getId(),
                        Collectors.mapping(CarResponse::from, Collectors.toList())));

        Map<Long, AppointmentRepository.CustomerBookings> bookingsByCustomer =
                appointmentRepository.bookingsPerCustomer().stream()
                        .collect(Collectors.toMap(AppointmentRepository.CustomerBookings::getCustomerId,
                                Function.identity()));

        Map<Long, AppointmentRepository.CustomerVisits> visitsByCustomer =
                appointmentRepository.completedVisitsPerCustomer().stream()
                        .collect(Collectors.toMap(AppointmentRepository.CustomerVisits::getCustomerId,
                                Function.identity()));

        return customerRepository.findAll(Sort.by("name")).stream()
                .map(customer -> {
                    AppointmentRepository.CustomerBookings bookings = bookingsByCustomer.get(customer.getId());
                    AppointmentRepository.CustomerVisits visits = visitsByCustomer.get(customer.getId());
                    return AdminCustomerResponse.from(
                            customer,
                            carsByCustomer.getOrDefault(customer.getId(), List.of()),
                            bookings == null ? 0 : bookings.getBookings(),
                            visits == null ? 0 : visits.getVisits(),
                            bookings == null ? BigDecimal.ZERO : bookings.getPaid(),
                            visits == null ? null : visits.getLastVisit());
                })
                .toList();
    }

    // One customer with their cars and every booking, newest first
    @Transactional(readOnly = true)
    public AdminCustomerDetailResponse get(Long customerId) {
        Customer customer = customerRepository.findById(customerId)
                .orElseThrow(() -> new ResourceNotFoundException("Customer " + customerId + " not found"));
        List<CarResponse> cars = carRepository.findByCustomerId(customerId).stream()
                .map(CarResponse::from)
                .toList();
        List<Appointment> bookings = appointmentRepository.findByCustomerIdOrderByAppointmentDateDesc(customerId);

        // This customer's bookings are already loaded, so the summary is worked out from them
        List<Appointment> completed = bookings.stream()
                .filter(booking -> booking.getStatus() == AppointmentStatus.COMPLETED)
                .toList();
        BigDecimal spent = bookings.stream()
                .map(Appointment::getAmountPaid)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        LocalDate lastVisit = completed.stream()
                .map(Appointment::getAppointmentDate)
                .max(Comparator.naturalOrder())
                .orElse(null);

        return new AdminCustomerDetailResponse(
                AdminCustomerResponse.from(customer, cars, bookings.size(), completed.size(), spent, lastVisit),
                bookings.stream().map(AppointmentResponse::from).toList());
    }
}
