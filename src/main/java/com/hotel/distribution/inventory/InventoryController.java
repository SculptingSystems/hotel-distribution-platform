package com.hotel.distribution.inventory;

import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
public class InventoryController {

    private final InventoryService service;

    public InventoryController(InventoryService service) {
        this.service = service;
    }

    // Supplier pushes availability + rates for a date range
    @PutMapping("/rate-plans/{id}/inventory")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void push(@PathVariable Long id,
                     @Valid @RequestBody InventoryDTO.PushRequest request) {
        service.push(id, request);
    }

    // Buyer searches for available rooms
    @GetMapping("/inventory/search")
    public List<InventoryDTO.SearchResult> search(
            @RequestParam String city,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate checkIn,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate checkOut) {
        return service.search(city, checkIn, checkOut);
    }
}
