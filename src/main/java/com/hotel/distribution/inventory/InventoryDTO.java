package com.hotel.distribution.inventory;

import com.hotel.distribution.rateplan.CancellationPolicy;
import com.hotel.distribution.rateplan.MealPlan;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.LocalDate;

public class InventoryDTO {

    // Supplier pushes rooms + rate for a date range in one call
    public record PushRequest(
        @NotNull(message = "From date is required") LocalDate fromDate,
        @NotNull(message = "To date is required") LocalDate toDate,
        @NotNull @Min(0) Integer availableRooms,
        BigDecimal rate   // nullable — falls back to rate plan base_rate if omitted
    ) {}

    // What a buyer sees in search results
    public record SearchResult(
        Long ratePlanId,
        String ratePlanName,
        CancellationPolicy cancellationPolicy,
        MealPlan mealPlan,
        Long roomTypeId,
        String roomTypeName,
        Long propertyId,
        String propertyName,
        String city,
        String country,
        Integer starRating,
        BigDecimal totalRate,   // sum of nightly rates across the stay
        int nights,
        int availableRooms      // minimum across all nights
    ) {}
}
