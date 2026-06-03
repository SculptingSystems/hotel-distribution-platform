package com.hotel.distribution.inventory;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public interface InventoryRepository extends JpaRepository<Inventory, Long> {

    // Upsert a single date — insert or update if already exists
    @Modifying
    @Query(value = """
            INSERT INTO inventory (rate_plan_id, date, available_rooms, rate, created_at, updated_at)
            VALUES (:ratePlanId, :date, :availableRooms, :rate, NOW(), NOW())
            ON CONFLICT (rate_plan_id, date) DO UPDATE
            SET available_rooms = EXCLUDED.available_rooms,
                rate             = EXCLUDED.rate,
                updated_at       = NOW()
            """, nativeQuery = true)
    void upsert(@Param("ratePlanId") Long ratePlanId,
                @Param("date") LocalDate date,
                @Param("availableRooms") Integer availableRooms,
                @Param("rate") BigDecimal rate);

    // Pessimistic write lock — used when creating/cancelling a booking to prevent double-booking
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT i FROM Inventory i
            WHERE i.ratePlan.id = :ratePlanId
              AND i.date >= :checkIn
              AND i.date < :checkOut
            ORDER BY i.date
            """)
    List<Inventory> lockForBooking(@Param("ratePlanId") Long ratePlanId,
                                   @Param("checkIn") LocalDate checkIn,
                                   @Param("checkOut") LocalDate checkOut);

    // Fetch all available inventory in a city for a date range — used by buyer search
    @Query("""
            SELECT i FROM Inventory i
            JOIN FETCH i.ratePlan rp
            JOIN FETCH rp.roomType rt
            JOIN FETCH rt.property p
            WHERE LOWER(p.city) = LOWER(:city)
              AND i.date >= :checkIn
              AND i.date < :checkOut
              AND i.availableRooms > 0
              AND rp.status = com.hotel.distribution.rateplan.RatePlanStatus.ACTIVE
              AND p.status = com.hotel.distribution.property.PropertyStatus.ACTIVE
            """)
    List<Inventory> findAvailableInCity(@Param("city") String city,
                                        @Param("checkIn") LocalDate checkIn,
                                        @Param("checkOut") LocalDate checkOut);
}
