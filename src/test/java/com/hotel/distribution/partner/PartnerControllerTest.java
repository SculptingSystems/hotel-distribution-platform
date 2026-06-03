package com.hotel.distribution.partner;

import com.hotel.distribution.auth.AuthDTO;
import com.hotel.distribution.booking.BookingRepository;
import com.hotel.distribution.contract.ContractRepository;
import com.hotel.distribution.inventory.InventoryRepository;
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
class PartnerControllerTest {

    @Autowired TestRestTemplate restTemplate;
    @Autowired PartnerRepository partnerRepository;
    @Autowired PropertyRepository propertyRepository;
    @Autowired RoomTypeRepository roomTypeRepository;
    @Autowired RatePlanRepository ratePlanRepository;
    @Autowired InventoryRepository inventoryRepository;
    @Autowired BookingRepository bookingRepository;
    @Autowired ContractRepository contractRepository;
    @Autowired WebhookOutboxRepository webhookOutboxRepository;

    private String token;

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
                new PartnerDTO.Request("Test User", "test@example.com", PartnerType.SUPPLIER, "pass123"),
                PartnerDTO.Response.class);
        token = restTemplate.postForObject("/auth/login",
                new AuthDTO.LoginRequest("test@example.com", "pass123"),
                AuthDTO.TokenResponse.class).token();
    }

    private HttpHeaders authHeaders() {
        HttpHeaders h = new HttpHeaders();
        h.setBearerAuth(token);
        return h;
    }

    @Test
    void createPartnerAndListIt() {
        PartnerDTO.Request request = new PartnerDTO.Request(
                "Marriott Hotels", "marriott@example.com", PartnerType.SUPPLIER, "secret99"
        );

        // POST /partners is public — no token needed
        ResponseEntity<PartnerDTO.Response> created =
                restTemplate.postForEntity("/partners", request, PartnerDTO.Response.class);

        assertThat(created.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(created.getBody().name()).isEqualTo("Marriott Hotels");
        assertThat(created.getBody().type()).isEqualTo(PartnerType.SUPPLIER);
        assertThat(created.getBody().status()).isEqualTo(PartnerStatus.ACTIVE);

        // GET /partners requires auth — returns paginated response
        ResponseEntity<String> list = restTemplate.exchange(
                "/partners", HttpMethod.GET, new HttpEntity<>(authHeaders()), String.class);

        assertThat(list.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(list.getBody()).contains("content");
    }
}
