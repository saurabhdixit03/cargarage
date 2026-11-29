package com.cargarage.backend.repository;

import com.cargarage.backend.entity.Appointment;
import com.cargarage.backend.entity.enums.AppointmentStatus;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface AppointmentRepository extends JpaRepository<Appointment, Long> {

    // List queries use @EntityGraph: the car, the items and each item's service are loaded in the SAME query.
    // Without it, every appointment in the list triggers extra queries (the N+1 problem).
    @EntityGraph(attributePaths = {"car", "discount", "items", "items.service"})
    List<Appointment> findByCustomerIdOrderByAppointmentDateDesc(Long customerId);

    @EntityGraph(attributePaths = {"customer", "car", "discount", "items", "items.service"})
    List<Appointment> findByStatusOrderByAppointmentDateAsc(AppointmentStatus status);

    // The admin's "all bookings" list. JpaRepository already has this method; it's redeclared here to add the graph.
    @Override
    @EntityGraph(attributePaths = {"customer", "car", "discount", "items", "items.service"})
    List<Appointment> findAll(Sort sort);

    Optional<Appointment> findByIdAndCustomerId(Long id, Long customerId);

    // For changes: locks the booking row (SELECT ... FOR UPDATE) until the transaction ends.
    // Plain SQL for the same reason as in CarRepository: it works the same on MySQL and TiDB.
    @Query(value = "SELECT * FROM appointments WHERE id = ?1 AND customer_id = ?2 FOR UPDATE", nativeQuery = true)
    Optional<Appointment> findLockedByIdAndCustomerId(Long id, Long customerId);

    // For admin actions: the admin may open any booking, so there's no customer filter
    @Query(value = "SELECT * FROM appointments WHERE id = ?1 FOR UPDATE", nativeQuery = true)
    Optional<Appointment> findLockedById(Long id);

    boolean existsByCarIdAndAppointmentDateAndStatusIn(Long carId, LocalDate appointmentDate,
                                                       Collection<AppointmentStatus> statuses);

    // Same check, but ignores one booking: the one being rescheduled
    boolean existsByCarIdAndAppointmentDateAndStatusInAndIdNot(Long carId, LocalDate appointmentDate,
                                                                Collection<AppointmentStatus> statuses, Long id);

    boolean existsByCarId(Long carId);

    long countByCustomerId(Long customerId);

    // ---------- Staff insights ----------
    // The database adds up the numbers (GROUP BY), so the server never loads every booking to count them.

    // Bookings per customer, in any status
    @Query("select a.customer.id as customerId, count(a) as bookings from Appointment a group by a.customer.id")
    List<CustomerBookings> countBookingsPerCustomer();

    // Completed visits per customer: how many, the money spent and the date of the last one
    @Query("""
            select a.customer.id as customerId, count(a) as visits,
                   sum(a.totalAmount) as spent, max(a.appointmentDate) as lastVisit
            from Appointment a
            where a.status = com.cargarage.backend.entity.enums.AppointmentStatus.COMPLETED
            group by a.customer.id""")
    List<CustomerVisits> completedVisitsPerCustomer();

    @Query("select a.status as status, count(a) as bookings from Appointment a group by a.status")
    List<StatusCount> countPerStatus();

    // All the money from completed visits; null when there are none yet
    @Query("select sum(a.totalAmount) from Appointment a "
            + "where a.status = com.cargarage.backend.entity.enums.AppointmentStatus.COMPLETED")
    BigDecimal totalCompletedRevenue();

    // Completed visits and their revenue per calendar month, from the given date on
    @Query("""
            select year(a.appointmentDate) as yearNumber, month(a.appointmentDate) as monthNumber,
                   count(a) as visits, sum(a.totalAmount) as revenue
            from Appointment a
            where a.status = com.cargarage.backend.entity.enums.AppointmentStatus.COMPLETED
              and a.appointmentDate >= :from
            group by year(a.appointmentDate), month(a.appointmentDate)""")
    List<MonthTotals> completedRevenuePerMonth(@Param("from") LocalDate from);

    // The most-booked services in completed visits; the Pageable decides how many rows come back
    @Query("""
            select i.service.id as serviceId, i.service.name as name,
                   count(i) as bookings, sum(i.price) as revenue
            from AppointmentItem i
            where i.appointment.status = com.cargarage.backend.entity.enums.AppointmentStatus.COMPLETED
            group by i.service.id, i.service.name
            order by count(i) desc, i.service.name""")
    List<ServiceTotals> topCompletedServices(Pageable pageable);

    // Open bookings (pending or accepted) between two dates, both included
    long countByStatusInAndAppointmentDateBetween(Collection<AppointmentStatus> statuses, LocalDate from, LocalDate to);

    // One row of each query above. Spring Data fills these in by matching the getter names to the "as" aliases.
    interface CustomerBookings {
        Long getCustomerId();
        Long getBookings();
    }

    interface CustomerVisits {
        Long getCustomerId();
        Long getVisits();
        BigDecimal getSpent();
        LocalDate getLastVisit();
    }

    interface StatusCount {
        AppointmentStatus getStatus();
        Long getBookings();
    }

    interface MonthTotals {
        Integer getYearNumber();
        Integer getMonthNumber();
        Long getVisits();
        BigDecimal getRevenue();
    }

    interface ServiceTotals {
        Long getServiceId();
        String getName();
        Long getBookings();
        BigDecimal getRevenue();
    }
}