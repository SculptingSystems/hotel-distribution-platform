package com.hotel.distribution.partner;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;

public class PartnerDTO {

    // What the caller sends in the request body (POST /partners)
    public record Request(
        @NotBlank(message = "Name is required") String name,
        @NotBlank @Email(message = "Valid email is required") String email,
        @NotNull(message = "Type must be SUPPLIER or BUYER") PartnerType type,
        @NotBlank(message = "Password is required") String password
    ) {}

    // Used to register or update a webhook URL on an existing partner account
    public record WebhookRequest(String url) {}

    // What we return in the response — never exposes the JPA entity directly
    public record Response(
        Long id,
        String name,
        String email,
        PartnerType type,
        PartnerStatus status,
        Instant createdAt
    ) {}
}
