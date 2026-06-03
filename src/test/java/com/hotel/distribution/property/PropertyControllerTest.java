package com.hotel.distribution.property;

import com.hotel.distribution.auth.AuthDTO;
import com.hotel.distribution.booking.BookingRepository;
import com.hotel.distribution.contract.ContractRepository;
import com.hotel.distribution.inventory.InventoryRepository;
import com.hotel.distribution.partner.PartnerDTO;
import com.hotel.distribution.partner.PartnerRepository;
import com.hotel.distribution.partner.PartnerType;
import com.hotel.distribution.rateplan.RatePlanRepository;
import com.hotel.distribution.webhook.WebhookOutboxRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.*;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class PropertyControllerTest {

    @Autowired TestRestTemplate restTemplate;
    @Autowired BookingRepository bookingRepository;
    @Autowired ContractRepository contractRepository;
    @Autowired InventoryRepository inventoryRepository;
    @Autowired RatePlanRepository ratePlanRepository;
    @Autowired RoomTypeRepository roomTypeRepository;
    @Autowired PropertyRepository propertyRepository;
    @Autowired PartnerRepository partnerRepository;
    @Autowired WebhookOutboxRepository webhookOutboxRepository;

    private String token;
    private Long partnerId;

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

        partnerId = restTemplate.postForEntity("/partners",
                new PartnerDTO.Request("Marriott Hotels", "marriott@example.com", PartnerType.SUPPLIER, "pass123"),
                PartnerDTO.Response.class).getBody().id();
        token = restTemplate.postForObject("/auth/login",
                new AuthDTO.LoginRequest("marriott@example.com", "pass123"),
                AuthDTO.TokenResponse.class).token();
    }

    private <T> HttpEntity<T> auth(T body) {
        HttpHeaders h = new HttpHeaders();
        h.setBearerAuth(token);
        return new HttpEntity<>(body, h);
    }

    private HttpEntity<Void> auth() {
        HttpHeaders h = new HttpHeaders();
        h.setBearerAuth(token);
        return new HttpEntity<>(h);
    }

    @Test
    void createPropertyWithRoomTypeAndList() {
        ResponseEntity<PropertyDTO.Response> propertyResp = restTemplate.exchange(
                "/properties", HttpMethod.POST,
                auth(new PropertyDTO.Request(partnerId, "Marriott London", "22 Park Lane", "London", "UK", 5)),
                PropertyDTO.Response.class);

        assertThat(propertyResp.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(propertyResp.getBody().status()).isEqualTo(PropertyStatus.PENDING_REVIEW);
        assertThat(propertyResp.getBody().partnerName()).isEqualTo("Marriott Hotels");
        Long propertyId = propertyResp.getBody().id();

        ResponseEntity<RoomTypeDTO.Response> roomResp = restTemplate.exchange(
                "/properties/" + propertyId + "/room-types", HttpMethod.POST,
                auth(new RoomTypeDTO.Request("Deluxe King", "Spacious room with king bed", 2, new BigDecimal("35.00"))),
                RoomTypeDTO.Response.class);

        assertThat(roomResp.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(roomResp.getBody().name()).isEqualTo("Deluxe King");

        RoomTypeDTO.Response[] rooms = restTemplate.exchange(
                "/properties/" + propertyId + "/room-types", HttpMethod.GET, auth(),
                RoomTypeDTO.Response[].class).getBody();

        assertThat(rooms).hasSize(1);
        assertThat(rooms[0].sizeSqm()).isEqualByComparingTo(new BigDecimal("35.00"));
    }

    @Test
    void getUnknownPropertyReturns404() {
        ResponseEntity<String> response = restTemplate.exchange(
                "/properties/99999", HttpMethod.GET, auth(), String.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }
}
