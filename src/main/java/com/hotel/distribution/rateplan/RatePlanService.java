package com.hotel.distribution.rateplan;

import com.hotel.distribution.common.ResourceNotFoundException;
import com.hotel.distribution.property.RoomType;
import com.hotel.distribution.property.RoomTypeRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional(readOnly = true)
public class RatePlanService {

    private final RatePlanRepository ratePlanRepository;
    private final RoomTypeRepository roomTypeRepository;

    public RatePlanService(RatePlanRepository ratePlanRepository,
                           RoomTypeRepository roomTypeRepository) {
        this.ratePlanRepository = ratePlanRepository;
        this.roomTypeRepository = roomTypeRepository;
    }

    public List<RatePlanDTO.Response> findByRoomType(Long roomTypeId) {
        if (!roomTypeRepository.existsById(roomTypeId)) {
            throw new ResourceNotFoundException("Room type not found: " + roomTypeId);
        }
        return ratePlanRepository.findByRoomTypeId(roomTypeId).stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public RatePlanDTO.Response create(Long roomTypeId, RatePlanDTO.Request request) {
        RoomType roomType = roomTypeRepository.findById(roomTypeId)
                .orElseThrow(() -> new ResourceNotFoundException("Room type not found: " + roomTypeId));

        RatePlan ratePlan = new RatePlan();
        ratePlan.setRoomType(roomType);
        ratePlan.setName(request.name());
        ratePlan.setDescription(request.description());
        ratePlan.setCancellationPolicy(request.cancellationPolicy());
        ratePlan.setMealPlan(request.mealPlan() != null ? request.mealPlan() : MealPlan.ROOM_ONLY);
        ratePlan.setBaseRate(request.baseRate());

        return toResponse(ratePlanRepository.save(ratePlan));
    }

    private RatePlanDTO.Response toResponse(RatePlan rp) {
        return new RatePlanDTO.Response(
                rp.getId(),
                rp.getRoomType().getId(),
                rp.getName(),
                rp.getDescription(),
                rp.getCancellationPolicy(),
                rp.getMealPlan(),
                rp.getBaseRate(),
                rp.getStatus(),
                rp.getCreatedAt()
        );
    }
}
