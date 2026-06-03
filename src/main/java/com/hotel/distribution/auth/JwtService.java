package com.hotel.distribution.auth;

import com.hotel.distribution.partner.Partner;
import com.hotel.distribution.partner.PartnerType;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.util.Date;
import java.util.Optional;

@Service
public class JwtService {

    @Value("${app.jwt.secret}")
    private String secret;

    @Value("${app.jwt.expiry-hours:24}")
    private long expiryHours;

    public String generateToken(Partner partner) {
        long expiryMs = expiryHours * 3600 * 1000;
        return Jwts.builder()
                .subject(String.valueOf(partner.getId()))
                .claim("type", partner.getType().name())
                .claim("email", partner.getEmail())
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + expiryMs))
                .signWith(signingKey())
                .compact();
    }

    // Returns empty if the token is invalid or expired
    public Optional<Claims> validate(String token) {
        try {
            Claims claims = Jwts.parser()
                    .verifyWith(signingKey())
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();
            return Optional.of(claims);
        } catch (JwtException | IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    public Long extractPartnerId(Claims claims) {
        return Long.parseLong(claims.getSubject());
    }

    public PartnerType extractPartnerType(Claims claims) {
        return PartnerType.valueOf(claims.get("type", String.class));
    }

    private SecretKey signingKey() {
        return Keys.hmacShaKeyFor(Decoders.BASE64.decode(secret));
    }
}
