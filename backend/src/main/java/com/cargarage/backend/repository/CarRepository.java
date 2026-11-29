package com.cargarage.backend.repository;

import com.cargarage.backend.entity.Car;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface CarRepository extends JpaRepository<Car, Long> {

    List<Car> findByCustomerId(Long customerId);

    Optional<Car> findByIdAndCustomerId(Long id, Long customerId);

    // Same as above, but locks the row (SELECT ... FOR UPDATE) until the transaction ends.
    // Plain SQL, so the lock works the same on MySQL and TiDB: Hibernate 7 would write
    // "FOR UPDATE OF <alias>", which TiDB doesn't accept.
    @Query(value = "SELECT * FROM cars WHERE id = ?1 AND customer_id = ?2 FOR UPDATE", nativeQuery = true)
    Optional<Car> findLockedByIdAndCustomerId(Long id, Long customerId);

    boolean existsByLicensePlate(String licensePlate);

    boolean existsByLicensePlateAndIdNot(String licensePlate, Long id);
}