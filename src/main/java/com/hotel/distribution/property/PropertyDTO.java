package com.hotel.distribution.property;

import jakarta.validation.constraints.*;
import java.time.Instant;

public class PropertyDTO {

    public record Request(
        @NotNull(message = "Partner ID is required") Long partnerId,
        @NotBlank(message = "Name is required") String name,
        @NotBlank(message = "Address is required") String address,
        @NotBlank(message = "City is required") String city,
        @NotBlank(message = "Country is required") String country,
        @Min(1) @Max(5) Integer starRating
    ) {}

    public record Response(
        Long id,
        Long partnerId,
        String partnerName,
        String name,
        String address,
        String city,
        String country,
        Integer starRating,
        PropertyStatus status,
        Instant createdAt
    ) {}
}
