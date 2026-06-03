package com.hotel.distribution.inventory;

import com.hotel.distribution.common.ResourceNotFoundException;
import com.hotel.distribution.property.Property;
import com.hotel.distribution.property.RoomType;
import com.hotel.distribution.rateplan.RatePlan;
import com.hotel.distribution.rateplan.RatePlanRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
public class InventoryService {

    private final InventoryRepository inventoryRepository;
    private final RatePlanRepository ratePlanRepository;

    public InventoryService(InventoryRepository inventoryRepository,
                            RatePlanRepository ratePlanRepository) {
        this.inventoryRepository = inventoryRepository;
        this.ratePlanRepository = ratePlanRepository;
    }

    @Transactional
    public void push(Long ratePlanId, InventoryDTO.PushRequest request) {
        if (!ratePlanRepository.existsById(ratePlanId)) {
            throw new ResourceNotFoundException("Rate plan not found: " + ratePlanId);
        }
        if (!request.toDate().isAfter(request.fromDate())) {
            throw new IllegalArgumentException("To date must be after from date");
        }

        // Iterate each night in the range and upsert
        LocalDate date = request.fromDate();
        while (!date.isAfter(request.toDate())) {
            inventoryRepository.upsert(ratePlanId, date, request.availableRooms(), request.rate());
            date = date.plusDays(1);
        }
    }

    public List<InventoryDTO.SearchResult> search(String city, LocalDate checkIn, LocalDate checkOut) {
        if (!checkOut.isAfter(checkIn)) {
            throw new IllegalArgumentException("Check-out must be after check-in");
        }
        long nights = ChronoUnit.DAYS.between(checkIn, checkOut);

        // One query fetches all available inventory in the city for the date range
        List<Inventory> available = inventoryRepository.findAvailableInCity(city, checkIn, checkOut);

        // Group by rate plan — a rate plan is only bookable if it has ALL nights covered
        Map<Long, List<Inventory>> byRatePlan = available.stream()
                .collect(Collectors.groupingBy(i -> i.getRatePlan().getId()));

        return byRatePlan.values().stream()
                .filter(nights_list -> nights_list.size() == nights)
                .map(inv -> toSearchResult(inv, (int) nights))
                .toList();
    }

    private InventoryDTO.SearchResult toSearchResult(List<Inventory> inv, int nights) {
        RatePlan rp = inv.get(0).getRatePlan();
        RoomType rt = rp.getRoomType();
        Property p = rt.getProperty();

        BigDecimal totalRate = inv.stream()
                .map(i -> i.getRate() != null ? i.getRate() : rp.getBaseRate())
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        int minRooms = inv.stream()
                .mapToInt(Inventory::getAvailableRooms)
                .min()
                .orElse(0);

        return new InventoryDTO.SearchResult(
                rp.getId(), rp.getName(), rp.getCancellationPolicy(), rp.getMealPlan(),
                rt.getId(), rt.getName(),
                p.getId(), p.getName(), p.getCity(), p.getCountry(), p.getStarRating(),
                totalRate, nights, minRooms
        );
    }
}
