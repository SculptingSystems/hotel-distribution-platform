package com.hotel.distribution.contract;

import com.hotel.distribution.auth.AuthDTO;
import com.hotel.distribution.booking.BookingRepository;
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

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ContractControllerTest {

    @Autowired TestRestTemplate restTemplate;
    @Autowired ContractRepository contractRepository;
    @Autowired BookingRepository bookingRepository;
    @Autowired InventoryRepository inventoryRepository;
    @Autowired RatePlanRepository ratePlanRepository;
    @Autowired RoomTypeRepository roomTypeRepository;
    @Autowired PropertyRepository propertyRepository;
    @Autowired PartnerRepository partnerRepository;
    @Autowired WebhookOutboxRepository webhookOutboxRepository;

    private String supplierToken;
    private String buyerToken;
    private Long buyerId;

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
                new PartnerDTO.Request("Marriott Hotels", "supplier@test.com", PartnerType.SUPPLIER, "pass123"),
                PartnerDTO.Response.class);
        supplierToken = restTemplate.postForObject("/auth/login",
                new AuthDTO.LoginRequest("supplier@test.com", "pass123"),
                AuthDTO.TokenResponse.class).token();

        buyerId = restTemplate.postForEntity("/partners",
                new PartnerDTO.Request("Expedia", "buyer@test.com", PartnerType.BUYER, "pass123"),
                PartnerDTO.Response.class).getBody().id();
        buyerToken = restTemplate.postForObject("/auth/login",
                new AuthDTO.LoginRequest("buyer@test.com", "pass123"),
                AuthDTO.TokenResponse.class).token();
    }

    private <T> HttpEntity<T> auth(T body, String token) {
        HttpHeaders h = new HttpHeaders();
        h.setBearerAuth(token);
        return new HttpEntity<>(body, h);
    }

    private HttpEntity<Void> auth(String token) {
        HttpHeaders h = new HttpHeaders();
        h.setBearerAuth(token);
        return new HttpEntity<>(h);
    }

    @Test
    void supplierCreatesAndActivatesContract() {
        // Create contract
        ResponseEntity<ContractDTO.Response> created = restTemplate.exchange(
                "/contracts", HttpMethod.POST,
                auth(new ContractDTO.Request(buyerId, LocalDate.of(2026, 1, 1), null), supplierToken),
                ContractDTO.Response.class);

        assertThat(created.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(created.getBody().status()).isEqualTo(ContractStatus.DRAFT);
        assertThat(created.getBody().buyerName()).isEqualTo("Expedia");
        assertThat(created.getBody().supplierName()).isEqualTo("Marriott Hotels");
        Long contractId = created.getBody().id();

        // Activate it
        ResponseEntity<ContractDTO.Response> activated = restTemplate.exchange(
                "/contracts/" + contractId + "/activate", HttpMethod.PUT,
                auth(supplierToken), ContractDTO.Response.class);

        assertThat(activated.getBody().status()).isEqualTo(ContractStatus.ACTIVE);

        // Supplier lists their contracts
        ResponseEntity<ContractDTO.Response[]> list = restTemplate.exchange(
                "/contracts", HttpMethod.GET, auth(supplierToken), ContractDTO.Response[].class);

        assertThat(list.getBody()).hasSize(1);

        // Buyer can also see their contracts
        ResponseEntity<ContractDTO.Response[]> buyerList = restTemplate.exchange(
                "/contracts", HttpMethod.GET, auth(buyerToken), ContractDTO.Response[].class);

        assertThat(buyerList.getBody()).hasSize(1);
    }

    @Test
    void buyerCannotCreateContract() {
        ResponseEntity<String> response = restTemplate.exchange(
                "/contracts", HttpMethod.POST,
                auth(new ContractDTO.Request(buyerId, LocalDate.of(2026, 1, 1), null), buyerToken),
                String.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    void terminatedContractCannotBeReactivated() {
        Long contractId = restTemplate.exchange("/contracts", HttpMethod.POST,
                auth(new ContractDTO.Request(buyerId, LocalDate.of(2026, 1, 1), null), supplierToken),
                ContractDTO.Response.class).getBody().id();

        restTemplate.exchange("/contracts/" + contractId + "/activate",
                HttpMethod.PUT, auth(supplierToken), ContractDTO.Response.class);

        restTemplate.exchange("/contracts/" + contractId + "/terminate",
                HttpMethod.PUT, auth(supplierToken), ContractDTO.Response.class);

        ResponseEntity<String> response = restTemplate.exchange(
                "/contracts/" + contractId + "/activate",
                HttpMethod.PUT, auth(supplierToken), String.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
    }
}
