package com.hotel.distribution.contract;

import com.hotel.distribution.auth.PartnerPrincipal;
import com.hotel.distribution.common.ForbiddenException;
import com.hotel.distribution.common.ResourceNotFoundException;
import com.hotel.distribution.partner.Partner;
import com.hotel.distribution.partner.PartnerRepository;
import com.hotel.distribution.partner.PartnerType;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional(readOnly = true)
public class ContractService {

    private final ContractRepository contractRepository;
    private final PartnerRepository partnerRepository;

    public ContractService(ContractRepository contractRepository,
                           PartnerRepository partnerRepository) {
        this.contractRepository = contractRepository;
        this.partnerRepository = partnerRepository;
    }

    public List<ContractDTO.Response> findMine() {
        return contractRepository.findByPartnerId(caller().id()).stream()
                .map(this::toResponse)
                .toList();
    }

    public ContractDTO.Response findById(Long id) {
        return toResponse(loadWithDetails(id));
    }

    @Transactional
    public ContractDTO.Response create(ContractDTO.Request request) {
        PartnerPrincipal me = caller();
        if (me.type() != PartnerType.SUPPLIER) {
            throw new ForbiddenException("Only SUPPLIER partners can create contracts");
        }

        Partner supplier = partnerRepository.findById(me.id())
                .orElseThrow(() -> new ResourceNotFoundException("Partner not found: " + me.id()));

        Partner buyer = partnerRepository.findById(request.buyerPartnerId())
                .orElseThrow(() -> new ResourceNotFoundException("Buyer not found: " + request.buyerPartnerId()));

        if (buyer.getType() != PartnerType.BUYER) {
            throw new IllegalArgumentException("Contract target must be a BUYER partner");
        }

        Contract contract = new Contract();
        contract.setSupplier(supplier);
        contract.setBuyer(buyer);
        contract.setStartDate(request.startDate());
        contract.setEndDate(request.endDate());

        return toResponse(contractRepository.save(contract));
    }

    @Transactional
    public ContractDTO.Response activate(Long id) {
        Contract contract = loadWithDetails(id);
        assertCallerIsSupplier(contract);
        validateTransition(contract.getStatus(), ContractStatus.ACTIVE);
        contract.setStatus(ContractStatus.ACTIVE);
        return toResponse(contractRepository.save(contract));
    }

    @Transactional
    public ContractDTO.Response terminate(Long id) {
        Contract contract = loadWithDetails(id);
        assertCallerIsSupplier(contract);
        validateTransition(contract.getStatus(), ContractStatus.TERMINATED);
        contract.setStatus(ContractStatus.TERMINATED);
        return toResponse(contractRepository.save(contract));
    }

    private void assertCallerIsSupplier(Contract contract) {
        PartnerPrincipal me = caller();
        if (!contract.getSupplier().getId().equals(me.id())) {
            throw new ForbiddenException("Only the contract's supplier can modify it");
        }
    }

    private void validateTransition(ContractStatus current, ContractStatus next) {
        boolean valid = switch (current) {
            case DRAFT  -> next == ContractStatus.ACTIVE || next == ContractStatus.TERMINATED;
            case ACTIVE -> next == ContractStatus.TERMINATED;
            case TERMINATED -> false;
        };
        if (!valid) {
            throw new IllegalStateException("Cannot transition contract from " + current + " to " + next);
        }
    }

    private PartnerPrincipal caller() {
        return (PartnerPrincipal) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
    }

    private Contract loadWithDetails(Long id) {
        return contractRepository.findByIdWithDetails(id)
                .orElseThrow(() -> new ResourceNotFoundException("Contract not found: " + id));
    }

    private ContractDTO.Response toResponse(Contract c) {
        return new ContractDTO.Response(
                c.getId(),
                c.getSupplier().getId(),
                c.getSupplier().getName(),
                c.getBuyer().getId(),
                c.getBuyer().getName(),
                c.getStatus(),
                c.getStartDate(),
                c.getEndDate(),
                c.getCreatedAt()
        );
    }
}
