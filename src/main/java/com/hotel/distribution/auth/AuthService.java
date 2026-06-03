package com.hotel.distribution.auth;

import com.hotel.distribution.partner.Partner;
import com.hotel.distribution.partner.PartnerRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.Optional;

@Service
public class AuthService {

    private final PartnerRepository partnerRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public AuthService(PartnerRepository partnerRepository,
                       PasswordEncoder passwordEncoder,
                       JwtService jwtService) {
        this.partnerRepository = partnerRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    // Returns empty if credentials are wrong — controller turns this into a 401 without throwing
    public Optional<AuthDTO.TokenResponse> login(AuthDTO.LoginRequest request) {
        return partnerRepository.findByEmail(request.email())
                .filter(p -> p.getPasswordHash() != null &&
                             passwordEncoder.matches(request.password(), p.getPasswordHash()))
                .map(this::toTokenResponse);
    }

    private AuthDTO.TokenResponse toTokenResponse(Partner partner) {
        return new AuthDTO.TokenResponse(
                jwtService.generateToken(partner),
                partner.getId(),
                partner.getType().name()
        );
    }
}
