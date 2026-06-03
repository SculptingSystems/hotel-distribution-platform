package com.hotel.distribution.booking;

import com.hotel.distribution.auth.AuthDTO;
import com.hotel.distribution.contract.ContractDTO;
import com.hotel.distribution.contract.ContractRepository;
import com.hotel.distribution.inventory.InventoryDTO;
import com.hotel.distribution.inventory.InventoryRepository;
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
class BookingControllerTest {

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

        buyerId = restTemplate.postForEntity("/partners",
                new PartnerDTO.Request("Expedia Agency", "buyer@test.com", PartnerType.BUYER, "pass123"),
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

    private Long setupSupplier(LocalDate from, LocalDate to, int rooms, BigDecimal nightlyRate) {
        Long supplierId = restTemplate.postForEntity("/partners",
                new PartnerDTO.Request("Marriott Hotels", "supplier@test.com", PartnerType.SUPPLIER, "pass123"),
                PartnerDTO.Response.class).getBody().id();

        supplierToken = restTemplate.postForObject("/auth/login",
                new AuthDTO.LoginRequest("supplier@test.com", "pass123"),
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
                auth(new RatePlanDTO.Request("Flexible Rate", null, CancellationPolicy.FLEXIBLE, null, nightlyRate), supplierToken),
                RatePlanDTO.Response.class).getBody().id();

        restTemplate.exchange("/rate-plans/" + ratePlanId + "/inventory", HttpMethod.PUT,
                auth(new InventoryDTO.PushRequest(from, to, rooms, nightlyRate), supplierToken), Void.class);

        // Establish and activate contract so the buyer can book
        Long contractId = restTemplate.exchange("/contracts", HttpMethod.POST,
                auth(new ContractDTO.Request(buyerId, LocalDate.of(2026, 1, 1), null), supplierToken),
                ContractDTO.Response.class).getBody().id();
        restTemplate.exchange("/contracts/" + contractId + "/activate",
                HttpMethod.PUT, auth(supplierToken), ContractDTO.Response.class);

        return ratePlanId;
    }

    @Test
    void createConfirmAndCancelBooking() {
        LocalDate checkIn  = LocalDate.of(2026, 10, 1);
        LocalDate checkOut = LocalDate.of(2026, 10, 3);

        Long ratePlanId = setupSupplier(checkIn, checkOut, 5, new BigDecimal("150.00"));

        // Create booking: 2 rooms × 2 nights × £150 = £600
        ResponseEntity<BookingDTO.Response> created = restTemplate.exchange(
                "/bookings", HttpMethod.POST,
                auth(new BookingDTO.Request(buyerId, ratePlanId, checkIn, checkOut, 2), buyerToken),
                BookingDTO.Response.class);

        assertThat(created.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(created.getBody().status()).isEqualTo(BookingStatus.CREATED);
        assertThat(created.getBody().totalRate()).isEqualByComparingTo(new BigDecimal("600.00"));
        assertThat(created.getBody().reference()).startsWith("BK-");
        assertThat(created.getBody().propertyName()).isEqualTo("Marriott London");
        Long bookingId = created.getBody().id();

        // Confirm
        ResponseEntity<BookingDTO.Response> confirmed = restTemplate.exchange(
                "/bookings/" + bookingId + "/confirm", HttpMethod.PUT, auth(buyerToken), BookingDTO.Response.class);
        assertThat(confirmed.getBody().status()).isEqualTo(BookingStatus.CONFIRMED);

        // Cancel — inventory restored
        ResponseEntity<BookingDTO.Response> cancelled = restTemplate.exchange(
                "/bookings/" + bookingId + "/cancel", HttpMethod.PUT, auth(buyerToken), BookingDTO.Response.class);
        assertThat(cancelled.getBody().status()).isEqualTo(BookingStatus.CANCELLED);

        // Verify inventory restored: rebook all 5 rooms
        ResponseEntity<BookingDTO.Response> rebooking = restTemplate.exchange(
                "/bookings", HttpMethod.POST,
                auth(new BookingDTO.Request(buyerId, ratePlanId, checkIn, checkOut, 5), buyerToken),
                BookingDTO.Response.class);
        assertThat(rebooking.getStatusCode()).isEqualTo(HttpStatus.CREATED);
    }

    @Test
    void buyerCanListTheirBookings() {
        LocalDate checkIn  = LocalDate.of(2026, 10, 15);
        LocalDate checkOut = LocalDate.of(2026, 10, 16);

        Long ratePlanId = setupSupplier(checkIn, checkOut, 5, new BigDecimal("99.00"));

        restTemplate.exchange("/bookings", HttpMethod.POST,
                auth(new BookingDTO.Request(buyerId, ratePlanId, checkIn, checkOut, 1), buyerToken),
                BookingDTO.Response.class);

        ResponseEntity<String> response = restTemplate.exchange(
                "/bookings", HttpMethod.GET, auth(buyerToken), String.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).contains("content");
    }

    @Test
    void insufficientInventoryReturns409() {
        LocalDate checkIn  = LocalDate.of(2026, 11, 1);
        LocalDate checkOut = LocalDate.of(2026, 11, 2);

        Long ratePlanId = setupSupplier(checkIn, checkOut, 1, new BigDecimal("200.00"));

        ResponseEntity<String> response = restTemplate.exchange(
                "/bookings", HttpMethod.POST,
                auth(new BookingDTO.Request(buyerId, ratePlanId, checkIn, checkOut, 2), buyerToken),
                String.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    void invalidStatusTransitionReturns422() {
        LocalDate checkIn  = LocalDate.of(2026, 12, 1);
        LocalDate checkOut = LocalDate.of(2026, 12, 2);

        Long ratePlanId = setupSupplier(checkIn, checkOut, 5, new BigDecimal("100.00"));

        Long bookingId = restTemplate.exchange("/bookings", HttpMethod.POST,
                auth(new BookingDTO.Request(buyerId, ratePlanId, checkIn, checkOut, 1), buyerToken),
                BookingDTO.Response.class).getBody().id();

        restTemplate.exchange("/bookings/" + bookingId + "/cancel",
                HttpMethod.PUT, auth(buyerToken), BookingDTO.Response.class);

        ResponseEntity<String> response = restTemplate.exchange(
                "/bookings/" + bookingId + "/confirm", HttpMethod.PUT, auth(buyerToken), String.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
    }
}
