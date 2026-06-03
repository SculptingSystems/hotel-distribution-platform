package com.hotel.distribution.booking;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface BookingRepository extends JpaRepository<Booking, Long> {

    // Eager-load all associations in one query to avoid N+1 when building the response
    @Query("""
            SELECT b FROM Booking b
            JOIN FETCH b.buyer
            JOIN FETCH b.ratePlan rp
            JOIN FETCH rp.roomType rt
            JOIN FETCH rt.property
            WHERE b.id = :id
            """)
    Optional<Booking> findByIdWithDetails(@Param("id") Long id);

    // N+1 fix: EntityGraph loads all ManyToOne associations in a single LEFT JOIN query
    @EntityGraph(attributePaths = {"buyer", "ratePlan", "ratePlan.roomType", "ratePlan.roomType.property"})
    Page<Booking> findByBuyer_Id(Long buyerId, Pageable pageable);

    // Used by soft-delete guard in PartnerService
    boolean existsByBuyer_IdAndStatusIn(Long buyerId, java.util.List<BookingStatus> statuses);
}
