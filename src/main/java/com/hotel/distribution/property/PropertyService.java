package com.hotel.distribution.property;

import com.hotel.distribution.common.PageResponse;
import com.hotel.distribution.common.ResourceNotFoundException;
import com.hotel.distribution.partner.Partner;
import com.hotel.distribution.partner.PartnerRepository;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional(readOnly = true)
public class PropertyService {

    private final PropertyRepository propertyRepository;
    private final RoomTypeRepository roomTypeRepository;
    private final PartnerRepository partnerRepository;

    public PropertyService(PropertyRepository propertyRepository,
                           RoomTypeRepository roomTypeRepository,
                           PartnerRepository partnerRepository) {
        this.propertyRepository = propertyRepository;
        this.roomTypeRepository = roomTypeRepository;
        this.partnerRepository = partnerRepository;
    }

    public PageResponse<PropertyDTO.Response> findAll(Pageable pageable) {
        return PageResponse.from(propertyRepository.findAll(pageable).map(this::toResponse));
    }

    public PropertyDTO.Response findById(Long id) {
        return propertyRepository.findById(id)
                .map(this::toResponse)
                .orElseThrow(() -> new ResourceNotFoundException("Property not found: " + id));
    }

    @Transactional
    public PropertyDTO.Response create(PropertyDTO.Request request) {
        Partner partner = partnerRepository.findById(request.partnerId())
                .orElseThrow(() -> new ResourceNotFoundException("Partner not found: " + request.partnerId()));

        Property property = new Property();
        property.setPartner(partner);
        property.setName(request.name());
        property.setAddress(request.address());
        property.setCity(request.city());
        property.setCountry(request.country());
        property.setStarRating(request.starRating());

        return toResponse(propertyRepository.save(property));
    }

    @Transactional
    public PropertyDTO.Response activate(Long id) {
        Property property = propertyRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Property not found: " + id));
        property.setStatus(PropertyStatus.ACTIVE);
        return toResponse(propertyRepository.save(property));
    }

    @Transactional
    public RoomTypeDTO.Response addRoomType(Long propertyId, RoomTypeDTO.Request request) {
        Property property = propertyRepository.findById(propertyId)
                .orElseThrow(() -> new ResourceNotFoundException("Property not found: " + propertyId));

        RoomType roomType = new RoomType();
        roomType.setProperty(property);
        roomType.setName(request.name());
        roomType.setDescription(request.description());
        roomType.setMaxOccupancy(request.maxOccupancy());
        roomType.setSizeSqm(request.sizeSqm());

        return toRoomTypeResponse(roomTypeRepository.save(roomType));
    }

    public List<RoomTypeDTO.Response> findRoomTypes(Long propertyId) {
        if (!propertyRepository.existsById(propertyId)) {
            throw new ResourceNotFoundException("Property not found: " + propertyId);
        }
        return roomTypeRepository.findByPropertyId(propertyId).stream()
                .map(this::toRoomTypeResponse)
                .toList();
    }

    private PropertyDTO.Response toResponse(Property p) {
        return new PropertyDTO.Response(
                p.getId(),
                p.getPartner().getId(),
                p.getPartner().getName(),
                p.getName(),
                p.getAddress(),
                p.getCity(),
                p.getCountry(),
                p.getStarRating(),
                p.getStatus(),
                p.getCreatedAt()
        );
    }

    private RoomTypeDTO.Response toRoomTypeResponse(RoomType rt) {
        return new RoomTypeDTO.Response(
                rt.getId(),
                rt.getProperty().getId(),
                rt.getName(),
                rt.getDescription(),
                rt.getMaxOccupancy(),
                rt.getSizeSqm(),
                rt.getCreatedAt()
        );
    }
}
