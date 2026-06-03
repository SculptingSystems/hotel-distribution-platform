package com.hotel.distribution.rateplan;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/room-types")
public class RatePlanController {

    private final RatePlanService service;

    public RatePlanController(RatePlanService service) {
        this.service = service;
    }

    @GetMapping("/{id}/rate-plans")
    public List<RatePlanDTO.Response> list(@PathVariable Long id) {
        return service.findByRoomType(id);
    }

    @PostMapping("/{id}/rate-plans")
    @ResponseStatus(HttpStatus.CREATED)
    public RatePlanDTO.Response create(@PathVariable Long id,
                                       @Valid @RequestBody RatePlanDTO.Request request) {
        return service.create(id, request);
    }
}
