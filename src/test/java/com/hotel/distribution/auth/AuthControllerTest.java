package com.hotel.distribution.auth;

import com.hotel.distribution.booking.BookingRepository;
import com.hotel.distribution.contract.ContractRepository;
import com.hotel.distribution.inventory.InventoryRepository;
import com.hotel.distribution.partner.PartnerDTO;
import com.hotel.distribution.partner.PartnerRepository;
import com.hotel.distribution.partner.PartnerType;
import com.hotel.distribution.property.PropertyRepository;
import com.hotel.distribution.property.RoomTypeRepository;
import com.hotel.distribution.rateplan.RatePlanRepository;
import com.hotel.distribution.webhook.WebhookOutboxRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.*;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class AuthControllerTest {

    @Autowired TestRestTemplate restTemplate;
    @Autowired PartnerRepository partnerRepository;
    @Autowired PropertyRepository propertyRepository;
    @Autowired RoomTypeRepository roomTypeRepository;
    @Autowired RatePlanRepository ratePlanRepository;
    @Autowired InventoryRepository inventoryRepository;
    @Autowired BookingRepository bookingRepository;
    @Autowired ContractRepository contractRepository;
    @Autowired WebhookOutboxRepository webhookOutboxRepository;

    @BeforeEach
    void setUp() {
        webhookOutboxRepository.deleteAll();
        inventoryRepository.deleteAll();
        bookingRepository.deleteAll();
        contractRepository.deleteAll();
        ratePlanRepository.deleteAll();
        roomTypeRepository.deleteAll();
        propertyRepository.deleteAll();
        partnerRepository.deleteAll();

        restTemplate.postForEntity("/partners",
                new PartnerDTO.Request("Test User", "user@example.com", PartnerType.SUPPLIER, "correct-pass"),
                PartnerDTO.Response.class);
    }

    @Test
    void loginWithValidCredentialsReturnsToken() {
        ResponseEntity<AuthDTO.TokenResponse> response = restTemplate.postForEntity(
                "/auth/login",
                new AuthDTO.LoginRequest("user@example.com", "correct-pass"),
                AuthDTO.TokenResponse.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody().token()).isNotBlank();
        assertThat(response.getBody().partnerType()).isEqualTo("SUPPLIER");
    }

    @Test
    void loginWithWrongPasswordReturns401() {
        ResponseEntity<String> response = restTemplate.postForEntity(
                "/auth/login",
                new AuthDTO.LoginRequest("user@example.com", "wrong-pass"),
                String.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void protectedEndpointWithoutTokenReturns401() {
        ResponseEntity<String> response = restTemplate.getForEntity("/partners", String.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void protectedEndpointWithValidTokenReturns200() {
        String token = restTemplate.postForObject("/auth/login",
                new AuthDTO.LoginRequest("user@example.com", "correct-pass"),
                AuthDTO.TokenResponse.class).token();

        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(token);

        ResponseEntity<String> response = restTemplate.exchange(
                "/partners", HttpMethod.GET, new HttpEntity<>(headers), String.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).contains("content"); // paginated response
    }
}
