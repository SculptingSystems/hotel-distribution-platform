package com.hotel.distribution.booking;

import com.hotel.distribution.common.PageResponse;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/bookings")
public class BookingController {

    private final BookingService service;

    public BookingController(BookingService service) {
        this.service = service;
    }

    @GetMapping
    public PageResponse<BookingDTO.Response> list(@PageableDefault(size = 20) Pageable pageable) {
        return service.findMyBookings(pageable);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public BookingDTO.Response create(@Valid @RequestBody BookingDTO.Request request) {
        return service.create(request);
    }

    @GetMapping("/{id}")
    public BookingDTO.Response get(@PathVariable Long id) {
        return service.findById(id);
    }

    @PutMapping("/{id}/confirm")
    public BookingDTO.Response confirm(@PathVariable Long id) {
        return service.confirm(id);
    }

    @PutMapping("/{id}/cancel")
    public BookingDTO.Response cancel(@PathVariable Long id) {
        return service.cancel(id);
    }
}
