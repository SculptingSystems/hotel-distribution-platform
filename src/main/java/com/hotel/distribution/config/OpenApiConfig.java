package com.hotel.distribution.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI openAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("Hotel Distribution Platform API")
                        .description("""
                                B2B hotel distribution backend connecting hotel suppliers with travel buyers.

                                **Supplier flow:** Register → Create property → Add room types → Define rate plans → Push inventory → Offer contracts

                                **Buyer flow:** Register → Search inventory → Book → Confirm or Cancel

                                All protected endpoints require a Bearer JWT token obtained from `POST /auth/login`.
                                """)
                        .version("1.0.0")
                        .license(new License().name("MIT")
                                .url("https://github.com/SculptingSystems/hotel-distribution-platform/blob/main/LICENSE")))
                .addSecurityItem(new SecurityRequirement().addList("Bearer"))
                .components(new Components()
                        .addSecuritySchemes("Bearer", new SecurityScheme()
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")
                                .description("JWT token from POST /auth/login")));
    }
}
