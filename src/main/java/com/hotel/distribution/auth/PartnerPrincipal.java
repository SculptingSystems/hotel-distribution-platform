package com.hotel.distribution.auth;

import com.hotel.distribution.partner.PartnerType;

// Stored in the SecurityContext after a JWT is validated — available via Authentication.getPrincipal()
public record PartnerPrincipal(Long id, PartnerType type) {}
