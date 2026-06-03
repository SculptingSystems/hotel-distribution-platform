package com.hotel.distribution.inventory;

import com.hotel.distribution.auth.AuthDTO;
import com.hotel.distribution.booking.BookingRepository;
import com.hotel.distribution.contract.ContractRepository;
import com.hotel.distribution.partner.PartnerDTO;
import com.hotel.distribution.partner.PartnerRepository;
import com.hotel.distribution.partner.PartnerType;
import com.hotel.distribution.property.PropertyDTO;
import com.hotel.distribution.property.PropertyRepository;
import com.hotel.distribution.property.RoomTypeDTO;
import com.hotel.distribution.property.RoomTypeRepository;
import com.hotel.distribution.rateplan.CancellationPolicy;
import com.hotel.distribution.rateplan.RatePlanDTO;
import com.hotel.distribution.rateplan.RatePlanRepository;
import com.hotel.distribution.webhook.WebhookOutboxRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.*;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class InventoryControllerTest {

    @Autowired TestRestTemplate restTemplate;
    @Autowired BookingRepository bookingRepository;
    @Autowired ContractRepository contractRepository;
    @Autowired InventoryRepository inventoryRepository;
    @Autowired RatePlanRepository ratePlanRepository;
    @Autowired RoomTypeRepository roomTypeRepository;
    @Autowired PropertyRepository propertyRepository;
    @Autowired PartnerRepository partnerRepository;
    @Autowired WebhookOutboxRepository webhookOutboxRepository;

    private String supplierToken;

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

    private Long setupSupplierChain(LocalDate from, LocalDate to, int rooms, BigDecimal rate) {
        Long supplierId = restTemplate.postForEntity("/partners",
                new PartnerDTO.Request("Marriott Hotels", "marriott@example.com", PartnerType.SUPPLIER, "pass123"),
                PartnerDTO.Response.class).getBody().id();

        supplierToken = restTemplate.postForObject("/auth/login",
                new AuthDTO.LoginRequest("marriott@example.com", "pass123"),
                AuthDTO.TokenResponse.class).token();

        Long propertyId = restTemplate.exchange("/properties", HttpMethod.POST,
                auth(new PropertyDTO.Request(supplierId, "Marriott London", "22 Park Lane", "London", "UK", 5), supplierToken),
                PropertyDTO.Response.class).getBody().id();

        restTemplate.exchange("/properties/" + propertyId + "/activate",
                HttpMethod.PUT, auth(supplierToken), PropertyDTO.Response.class);

        Long roomTypeId = restTemplate.exchange("/properties/" + propertyId + "/room-types", HttpMethod.POST,
                auth(new RoomTypeDTO.Request("Deluxe King", "King bed", 2, new BigDecimal("35.00")), supplierToken),
                RoomTypeDTO.Response.class).getBody().id();

        Long ratePlanId = restTemplate.exchange("/room-types/" + roomTypeId + "/rate-plans", HttpMethod.POST,
                auth(new RatePlanDTO.Request("Flexible Rate", null, CancellationPolicy.FLEXIBLE, null, rate), supplierToken),
                RatePlanDTO.Response.class).getBody().id();

        restTemplate.exchange("/rate-plans/" + ratePlanId + "/inventory", HttpMethod.PUT,
                auth(new InventoryDTO.PushRequest(from, to, rooms, rate), supplierToken), Void.class);

        return ratePlanId;
    }

    @Test
    void fullSupplierToBuyerFlow() {
        LocalDate checkIn  = LocalDate.of(2026, 9, 1);
        LocalDate checkOut = LocalDate.of(2026, 9, 4);

        setupSupplierChain(checkIn, checkOut, 10, new BigDecimal("180.00"));

        // Inventory search is public — no token needed
        ResponseEntity<InventoryDTO.SearchResult[]> searchResp = restTemplate.getForEntity(
                "/inventory/search?city=London&checkIn=2026-09-01&checkOut=2026-09-04",
                InventoryDTO.SearchResult[].class);

        assertThat(searchResp.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(searchResp.getBody()).hasSize(1);

        InventoryDTO.SearchResult result = searchResp.getBody()[0];
        assertThat(result.propertyName()).isEqualTo("Marriott London");
        assertThat(result.nights()).isEqualTo(3);
        assertThat(result.availableRooms()).isEqualTo(10);
        assertThat(result.totalRate()).isEqualByComparingTo(new BigDecimal("540.00"));
    }

    @Test
    void searchReturnsEmptyWhenNoAvailability() {
        ResponseEntity<InventoryDTO.SearchResult[]> response = restTemplate.getForEntity(
                "/inventory/search?city=Paris&checkIn=2026-09-01&checkOut=2026-09-03",
                InventoryDTO.SearchResult[].class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isEmpty();
    }
}
