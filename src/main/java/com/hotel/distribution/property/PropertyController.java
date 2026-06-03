package com.hotel.distribution.property;

import com.hotel.distribution.common.PageResponse;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/properties")
public class PropertyController {

    private final PropertyService service;

    public PropertyController(PropertyService service) {
        this.service = service;
    }

    @GetMapping
    public PageResponse<PropertyDTO.Response> list(@PageableDefault(size = 20) Pageable pageable) {
        return service.findAll(pageable);
    }

    @GetMapping("/{id}")
    public PropertyDTO.Response get(@PathVariable Long id) {
        return service.findById(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public PropertyDTO.Response create(@Valid @RequestBody PropertyDTO.Request request) {
        return service.create(request);
    }

    @PutMapping("/{id}/activate")
    public PropertyDTO.Response activate(@PathVariable Long id) {
        return service.activate(id);
    }

    @PostMapping("/{id}/room-types")
    @ResponseStatus(HttpStatus.CREATED)
    public RoomTypeDTO.Response addRoomType(@PathVariable Long id,
                                             @Valid @RequestBody RoomTypeDTO.Request request) {
        return service.addRoomType(id, request);
    }

    @GetMapping("/{id}/room-types")
    public List<RoomTypeDTO.Response> listRoomTypes(@PathVariable Long id) {
        return service.findRoomTypes(id);
    }
}
