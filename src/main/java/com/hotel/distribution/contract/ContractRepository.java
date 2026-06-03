package com.hotel.distribution.contract;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ContractRepository extends JpaRepository<Contract, Long> {

    @Query("""
            SELECT c FROM Contract c
            JOIN FETCH c.supplier
            JOIN FETCH c.buyer
            WHERE c.id = :id
            """)
    Optional<Contract> findByIdWithDetails(@Param("id") Long id);

    @Query("""
            SELECT c FROM Contract c
            JOIN FETCH c.supplier
            JOIN FETCH c.buyer
            WHERE c.supplier.id = :partnerId OR c.buyer.id = :partnerId
            """)
    List<Contract> findByPartnerId(@Param("partnerId") Long partnerId);

    // Used by BookingService to enforce contract-gated bookings
    boolean existsBySupplier_IdAndBuyer_IdAndStatus(Long supplierId, Long buyerId, ContractStatus status);

    // Used by soft-delete guard in PartnerService
    boolean existsBySupplier_IdAndStatus(Long supplierId, ContractStatus status);
    boolean existsByBuyer_IdAndStatus(Long buyerId, ContractStatus status);
}
