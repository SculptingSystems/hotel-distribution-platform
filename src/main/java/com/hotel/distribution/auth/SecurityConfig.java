package com.hotel.distribution.auth;

import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.util.matcher.AntPathRequestMatcher;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    private final JwtAuthFilter jwtAuthFilter;

    public SecurityConfig(JwtAuthFilter jwtAuthFilter) {
        this.jwtAuthFilter = jwtAuthFilter;
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        return http
                .csrf(csrf -> csrf.disable())
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        // Public
                        .requestMatchers(HttpMethod.POST, "/auth/login").permitAll()
                        .requestMatchers(HttpMethod.POST, "/partners").permitAll()
                        .requestMatchers(HttpMethod.GET, "/inventory/search").permitAll()
                        .requestMatchers("/actuator/**").permitAll()
                        .requestMatchers("/error").permitAll()
                        // Supplier-only
                        .requestMatchers(HttpMethod.POST, "/properties").hasRole("SUPPLIER")
                        .requestMatchers(HttpMethod.PUT, "/properties/*/activate").hasRole("SUPPLIER")
                        .requestMatchers(HttpMethod.POST, "/properties/*/room-types").hasRole("SUPPLIER")
                        .requestMatchers(HttpMethod.POST, "/room-types/*/rate-plans").hasRole("SUPPLIER")
                        .requestMatchers(HttpMethod.PUT, "/rate-plans/*/inventory").hasRole("SUPPLIER")
                        .requestMatchers(HttpMethod.POST, "/contracts").hasRole("SUPPLIER")
                        .requestMatchers(HttpMethod.PUT, "/contracts/*/activate").hasRole("SUPPLIER")
                        .requestMatchers(HttpMethod.PUT, "/contracts/*/terminate").hasRole("SUPPLIER")
                        // Buyer-only
                        .requestMatchers(HttpMethod.POST, "/bookings").hasRole("BUYER")
                        .requestMatchers(HttpMethod.PUT, "/bookings/*/confirm").hasRole("BUYER")
                        .requestMatchers(HttpMethod.PUT, "/bookings/*/cancel").hasRole("BUYER")
                        .requestMatchers(HttpMethod.GET, "/bookings").hasRole("BUYER")
                        .requestMatchers(HttpMethod.GET, "/bookings/*").hasRole("BUYER")
                        // Any authenticated user
                        .anyRequest().authenticated()
                )
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint((request, response, e) ->
                                response.sendError(HttpServletResponse.SC_UNAUTHORIZED, "Unauthorized"))
                )
                .addFilterBefore(jwtAuthFilter, UsernamePasswordAuthenticationFilter.class)
                .build();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    // Completely bypass the security filter chain for Swagger UI and OpenAPI spec.
    // permitAll() still processes through filters (triggering the auth entry point on redirects);
    // ignoring() skips the chain entirely.
    @Bean
    public org.springframework.security.config.annotation.web.configuration.WebSecurityCustomizer webSecurityCustomizer() {
        return web -> web.ignoring().requestMatchers(
                new AntPathRequestMatcher("/swagger-ui/**"),
                new AntPathRequestMatcher("/v3/api-docs/**"),
                new AntPathRequestMatcher("/swagger-ui.html")
        );
    }
}
