package com.hotel.distribution.partner;

import com.hotel.distribution.auth.PartnerPrincipal;
import com.hotel.distribution.booking.BookingRepository;
import com.hotel.distribution.booking.BookingStatus;
import com.hotel.distribution.common.ForbiddenException;
import com.hotel.distribution.common.PageResponse;
import com.hotel.distribution.common.ResourceNotFoundException;
import com.hotel.distribution.contract.ContractRepository;
import com.hotel.distribution.contract.ContractStatus;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

@Service
@Transactional(readOnly = true)
public class PartnerService {

    private final PartnerRepository repository;
    private final PasswordEncoder passwordEncoder;
    private final BookingRepository bookingRepository;
    private final ContractRepository contractRepository;

    public PartnerService(PartnerRepository repository,
                          PasswordEncoder passwordEncoder,
                          BookingRepository bookingRepository,
                          ContractRepository contractRepository) {
        this.repository = repository;
        this.passwordEncoder = passwordEncoder;
        this.bookingRepository = bookingRepository;
        this.contractRepository = contractRepository;
    }

    public PageResponse<PartnerDTO.Response> findAll(Pageable pageable) {
        return PageResponse.from(repository.findAll(pageable).map(this::toResponse));
    }

    @Transactional
    public PartnerDTO.Response create(PartnerDTO.Request request) {
        Partner partner = new Partner();
        partner.setName(request.name());
        partner.setEmail(request.email());
        partner.setType(request.type());
        partner.setPasswordHash(passwordEncoder.encode(request.password()));
        return toResponse(repository.save(partner));
    }

    @Transactional
    public PartnerDTO.Response registerWebhook(Long partnerId, String url) {
        PartnerPrincipal caller = caller();
        if (!caller.id().equals(partnerId)) {
            throw new ForbiddenException("You can only register webhooks for your own account");
        }
        Partner partner = repository.findById(partnerId)
                .orElseThrow(() -> new ResourceNotFoundException("Partner not found: " + partnerId));
        partner.setWebhookUrl(url);
        return toResponse(repository.save(partner));
    }

    @Transactional
    public void softDelete(Long id) {
        Partner partner = repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Partner not found: " + id));

        // Guard: active bookings (as buyer)
        if (bookingRepository.existsByBuyer_IdAndStatusIn(
                id, List.of(BookingStatus.CREATED, BookingStatus.CONFIRMED))) {
            throw new IllegalStateException("Cannot delete partner with active bookings");
        }
        // Guard: active contracts (as either side)
        if (contractRepository.existsBySupplier_IdAndStatus(id, ContractStatus.ACTIVE) ||
            contractRepository.existsByBuyer_IdAndStatus(id, ContractStatus.ACTIVE)) {
            throw new IllegalStateException("Cannot delete partner with active contracts");
        }

        partner.setDeletedAt(Instant.now());
        repository.save(partner);
    }

    private PartnerPrincipal caller() {
        return (PartnerPrincipal) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
    }

    private PartnerDTO.Response toResponse(Partner p) {
        return new PartnerDTO.Response(
                p.getId(),
                p.getName(),
                p.getEmail(),
                p.getType(),
                p.getStatus(),
                p.getCreatedAt()
        );
    }
}
