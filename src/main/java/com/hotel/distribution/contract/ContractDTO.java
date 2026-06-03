package com.hotel.distribution.contract;

import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.time.LocalDate;

public class ContractDTO {

    public record Request(
        @NotNull(message = "Buyer partner ID is required") Long buyerPartnerId,
        @NotNull(message = "Start date is required") LocalDate startDate,
        LocalDate endDate   // null means open-ended
    ) {}

    public record Response(
        Long id,
        Long supplierPartnerId,
        String supplierName,
        Long buyerPartnerId,
        String buyerName,
        ContractStatus status,
        LocalDate startDate,
        LocalDate endDate,
        Instant createdAt
    ) {}
}
