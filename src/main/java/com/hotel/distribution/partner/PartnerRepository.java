package com.hotel.distribution.partner;

import org.springframework.data.jpa.repository.JpaRepository;

public interface PartnerRepository extends JpaRepository<Partner, Long> {
    java.util.Optional<Partner> findByEmail(String email);
}
