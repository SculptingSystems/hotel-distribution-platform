package com.hotel.distribution.booking;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

public class BookingDTO {

    public record Request(
        @NotNull(message = "Buyer partner ID is required") Long buyerPartnerId,
        @NotNull(message = "Rate plan ID is required") Long ratePlanId,
        @NotNull(message = "Check-in date is required") LocalDate checkIn,
        @NotNull(message = "Check-out date is required") LocalDate checkOut,
        @NotNull @Min(1) Integer roomsBooked
    ) {}

    public record Response(
        Long id,
        String reference,
        Long buyerPartnerId,
        Long ratePlanId,
        String propertyName,
        String roomTypeName,
        String ratePlanName,
        LocalDate checkIn,
        LocalDate checkOut,
        Integer roomsBooked,
        BigDecimal totalRate,
        BookingStatus status,
        Instant createdAt
    ) {}
}
