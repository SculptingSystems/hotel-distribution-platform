package com.hotel.distribution.rateplan;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface RatePlanRepository extends JpaRepository<RatePlan, Long> {
    List<RatePlan> findByRoomTypeId(Long roomTypeId);
}
