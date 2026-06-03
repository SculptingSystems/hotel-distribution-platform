package com.hotel.distribution.booking;

import com.hotel.distribution.auth.PartnerPrincipal;
import com.hotel.distribution.common.ForbiddenException;
import com.hotel.distribution.common.InsufficientInventoryException;
import com.hotel.distribution.common.PageResponse;
import com.hotel.distribution.common.ResourceNotFoundException;
import com.hotel.distribution.contract.ContractRepository;
import com.hotel.distribution.contract.ContractStatus;
import com.hotel.distribution.inventory.Inventory;
import com.hotel.distribution.inventory.InventoryRepository;
import com.hotel.distribution.partner.Partner;
import com.hotel.distribution.partner.PartnerRepository;
import com.hotel.distribution.partner.PartnerType;
import com.hotel.distribution.property.Property;
import com.hotel.distribution.property.RoomType;
import com.hotel.distribution.rateplan.RatePlan;
import com.hotel.distribution.rateplan.RatePlanRepository;
import com.hotel.distribution.webhook.WebhookOutboxService;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class BookingService {

    private final BookingRepository bookingRepository;
    private final InventoryRepository inventoryRepository;
    private final RatePlanRepository ratePlanRepository;
    private final PartnerRepository partnerRepository;
    private final ContractRepository contractRepository;
    private final WebhookOutboxService webhookOutboxService;
    private final MeterRegistry meterRegistry;

    public BookingService(BookingRepository bookingRepository,
                          InventoryRepository inventoryRepository,
                          RatePlanRepository ratePlanRepository,
                          PartnerRepository partnerRepository,
                          ContractRepository contractRepository,
                          WebhookOutboxService webhookOutboxService,
                          MeterRegistry meterRegistry) {
        this.bookingRepository = bookingRepository;
        this.inventoryRepository = inventoryRepository;
        this.ratePlanRepository = ratePlanRepository;
        this.partnerRepository = partnerRepository;
        this.contractRepository = contractRepository;
        this.webhookOutboxService = webhookOutboxService;
        this.meterRegistry = meterRegistry;
    }

    public BookingDTO.Response findById(Long id) {
        return bookingRepository.findByIdWithDetails(id)
                .map(this::toResponse)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found: " + id));
    }

    public PageResponse<BookingDTO.Response> findMyBookings(Pageable pageable) {
        Long callerId = ((PartnerPrincipal) SecurityContextHolder.getContext()
                .getAuthentication().getPrincipal()).id();
        return PageResponse.from(
                bookingRepository.findByBuyer_Id(callerId, pageable).map(this::toResponse));
    }

    @Transactional
    public BookingDTO.Response create(BookingDTO.Request request) {
        Partner buyer = partnerRepository.findById(request.buyerPartnerId())
                .orElseThrow(() -> new ResourceNotFoundException("Partner not found: " + request.buyerPartnerId()));
        if (buyer.getType() != PartnerType.BUYER) {
            throw new IllegalArgumentException("Partner " + request.buyerPartnerId() + " must be of type BUYER");
        }

        RatePlan ratePlan = ratePlanRepository.findById(request.ratePlanId())
                .orElseThrow(() -> new ResourceNotFoundException("Rate plan not found: " + request.ratePlanId()));

        if (!request.checkOut().isAfter(request.checkIn())) {
            throw new IllegalArgumentException("Check-out must be after check-in");
        }

        // Contract gate: buyer must have an active contract with the rate plan's supplier
        Long supplierId = ratePlan.getRoomType().getProperty().getPartner().getId();
        if (!contractRepository.existsBySupplier_IdAndBuyer_IdAndStatus(
                supplierId, buyer.getId(), ContractStatus.ACTIVE)) {
            throw new ForbiddenException(
                    "No active contract with this supplier. Contact the hotel to establish a contract.");
        }

        long nights = ChronoUnit.DAYS.between(request.checkIn(), request.checkOut());

        // Acquire pessimistic write locks on all inventory rows for this date range.
        // Any concurrent booking attempt for the same dates will wait here.
        List<Inventory> locked = inventoryRepository.lockForBooking(
                ratePlan.getId(), request.checkIn(), request.checkOut());

        if (locked.size() < nights) {
            throw new InsufficientInventoryException(
                    "Inventory not available for all " + nights + " nights requested");
        }

        for (Inventory inv : locked) {
            if (inv.getAvailableRooms() < request.roomsBooked()) {
                throw new InsufficientInventoryException(
                        "Only " + inv.getAvailableRooms() + " rooms available on " + inv.getDate());
            }
        }

        // Decrement inventory and calculate total rate (locked at booking time)
        BigDecimal nightlyRateSum = BigDecimal.ZERO;
        for (Inventory inv : locked) {
            BigDecimal nightlyRate = inv.getRate() != null ? inv.getRate() : ratePlan.getBaseRate();
            nightlyRateSum = nightlyRateSum.add(nightlyRate);
            inv.setAvailableRooms(inv.getAvailableRooms() - request.roomsBooked());
        }
        inventoryRepository.saveAll(locked);

        BigDecimal totalRate = nightlyRateSum.multiply(new BigDecimal(request.roomsBooked()));

        Booking booking = new Booking();
        booking.setBuyer(buyer);
        booking.setRatePlan(ratePlan);
        booking.setCheckIn(request.checkIn());
        booking.setCheckOut(request.checkOut());
        booking.setRoomsBooked(request.roomsBooked());
        booking.setTotalRate(totalRate);
        booking.setReference("BK-" + UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase());

        Booking saved = bookingRepository.save(booking);
        BookingDTO.Response response = toResponse(bookingRepository.findByIdWithDetails(saved.getId()).orElseThrow());
        meterRegistry.counter("hotel.bookings", "event", "created").increment();
        webhookOutboxService.enqueue(buyer, "BOOKING_CREATED", response);
        return response;
    }

    @Transactional
    public BookingDTO.Response confirm(Long id) {
        Booking booking = getWithDetails(id);
        validateTransition(booking.getStatus(), BookingStatus.CONFIRMED);
        booking.setStatus(BookingStatus.CONFIRMED);
        BookingDTO.Response response = toResponse(bookingRepository.save(booking));
        meterRegistry.counter("hotel.bookings", "event", "confirmed").increment();
        webhookOutboxService.enqueue(booking.getBuyer(), "BOOKING_CONFIRMED", response);
        return response;
    }

    @Transactional
    public BookingDTO.Response cancel(Long id) {
        Booking booking = getWithDetails(id);
        validateTransition(booking.getStatus(), BookingStatus.CANCELLED);

        List<Inventory> locked = inventoryRepository.lockForBooking(
                booking.getRatePlan().getId(), booking.getCheckIn(), booking.getCheckOut());
        for (Inventory inv : locked) {
            inv.setAvailableRooms(inv.getAvailableRooms() + booking.getRoomsBooked());
        }
        inventoryRepository.saveAll(locked);

        booking.setStatus(BookingStatus.CANCELLED);
        BookingDTO.Response response = toResponse(bookingRepository.save(booking));
        meterRegistry.counter("hotel.bookings", "event", "cancelled").increment();
        webhookOutboxService.enqueue(booking.getBuyer(), "BOOKING_CANCELLED", response);
        return response;
    }

    private void validateTransition(BookingStatus current, BookingStatus next) {
        boolean valid = switch (current) {
            case CREATED   -> next == BookingStatus.CONFIRMED || next == BookingStatus.CANCELLED;
            case CONFIRMED -> next == BookingStatus.CANCELLED || next == BookingStatus.COMPLETED;
            case CANCELLED, COMPLETED -> false;
        };
        if (!valid) {
            throw new IllegalStateException(
                    "Cannot transition booking from " + current + " to " + next);
        }
    }

    private Booking getWithDetails(Long id) {
        return bookingRepository.findByIdWithDetails(id)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found: " + id));
    }

    private BookingDTO.Response toResponse(Booking b) {
        RatePlan rp = b.getRatePlan();
        RoomType rt = rp.getRoomType();
        Property p = rt.getProperty();

        return new BookingDTO.Response(
                b.getId(),
                b.getReference(),
                b.getBuyer().getId(),
                rp.getId(),
                p.getName(),
                rt.getName(),
                rp.getName(),
                b.getCheckIn(),
                b.getCheckOut(),
                b.getRoomsBooked(),
                b.getTotalRate(),
                b.getStatus(),
                b.getCreatedAt()
        );
    }
}
