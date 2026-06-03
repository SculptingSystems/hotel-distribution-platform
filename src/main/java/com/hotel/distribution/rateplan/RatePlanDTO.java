package com.hotel.distribution.rateplan;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.Instant;

public class RatePlanDTO {

    public record Request(
        @NotBlank(message = "Name is required") String name,
        String description,
        @NotNull(message = "Cancellation policy is required") CancellationPolicy cancellationPolicy,
        MealPlan mealPlan,
        @NotNull @DecimalMin(value = "0.01", message = "Base rate must be positive") BigDecimal baseRate
    ) {}

    public record Response(
        Long id,
        Long roomTypeId,
        String name,
        String description,
        CancellationPolicy cancellationPolicy,
        MealPlan mealPlan,
        BigDecimal baseRate,
        RatePlanStatus status,
        Instant createdAt
    ) {}
}
