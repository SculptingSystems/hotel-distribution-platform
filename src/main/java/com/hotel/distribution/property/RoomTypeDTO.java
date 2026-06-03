package com.hotel.distribution.property;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.Instant;

public class RoomTypeDTO {

    public record Request(
        @NotBlank(message = "Name is required") String name,
        String description,
        @NotNull @Min(1) Integer maxOccupancy,
        BigDecimal sizeSqm
    ) {}

    public record Response(
        Long id,
        Long propertyId,
        String name,
        String description,
        Integer maxOccupancy,
        BigDecimal sizeSqm,
        Instant createdAt
    ) {}
}
