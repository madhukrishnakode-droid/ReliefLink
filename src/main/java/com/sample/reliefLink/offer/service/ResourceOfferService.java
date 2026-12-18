package com.sample.reliefLink.offer.service;

import com.sample.reliefLink.audit.service.AuditService;
import com.sample.reliefLink.exception.BadRequestException;
import com.sample.reliefLink.exception.ForbiddenOperationException;
import com.sample.reliefLink.exception.InsufficientQuantityException;
import com.sample.reliefLink.exception.InvalidStateTransitionException;
import com.sample.reliefLink.exception.ResourceNotFoundException;
import com.sample.reliefLink.offer.dto.CoordinatorOfferResponseDTO;
import com.sample.reliefLink.offer.dto.PagedResponseDTO;
import com.sample.reliefLink.offer.dto.ResourceOfferRequestDTO;
import com.sample.reliefLink.offer.dto.ResourceOfferResponseDTO;
import com.sample.reliefLink.offer.dto.ResourceQuantityUpdateDTO;
import com.sample.reliefLink.offer.entity.ResourceOffer;
import com.sample.reliefLink.offer.enums.OfferStatus;
import com.sample.reliefLink.offer.enums.ResourceCategory;
import com.sample.reliefLink.offer.repository.ResourceOfferRepository;
import com.sample.reliefLink.offer.repository.ResourceOfferSpecifications;
import com.sample.reliefLink.partner.entity.PartnerOrganization;
import com.sample.reliefLink.partner.enums.VerificationStatus;
import com.sample.reliefLink.partner.repository.PartnerRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

@Service
public class ResourceOfferService implements OfferAllocationContract {

    private static final String ENTITY_OFFER = "RESOURCE_OFFER";
    private static final int MAX_PAGE_SIZE = 50;
    private static final Set<String> ALLOWED_SORT_FIELDS = Set.of(
            "createdAt", "quantity", "availableQuantity", "availableUntil", "updatedAt");

    private final ResourceOfferRepository offerRepository;
    private final PartnerRepository partnerRepository;
    private final AuditService auditService;

    public ResourceOfferService(
            ResourceOfferRepository offerRepository,
            PartnerRepository partnerRepository,
            AuditService auditService) {
        this.offerRepository = offerRepository;
        this.partnerRepository = partnerRepository;
        this.auditService = auditService;
    }

    @Transactional
    public ResourceOfferResponseDTO createOffer(
            Long partnerId,
            ResourceOfferRequestDTO request,
            String actorEmail) {
        PartnerOrganization partner = partnerRepository.findById(partnerId)
                .orElseThrow(() -> new ResourceNotFoundException("Partner organization not found"));

        if (partner.getVerificationStatus() != VerificationStatus.VERIFIED) {
            throw new ForbiddenOperationException("Only verified partners can publish resources");
        }

        LocalDateTime now = LocalDateTime.now();
        if (!request.getAvailableUntil().isAfter(request.getAvailableFrom())) {
            throw new BadRequestException("End time must be after start time");
        }
        if (!request.getAvailableUntil().isAfter(now)) {
            throw new BadRequestException("End time must be in the future");
        }

        ResourceOffer offer = new ResourceOffer();
        offer.setPartner(partner);
        offer.setCategory(request.getCategory());
        offer.setTitle(trimToNull(request.getTitle()));
        offer.setDescription(trimToNull(request.getDescription()));
        offer.setQuantity(request.getQuantity());
        offer.setAvailableQuantity(request.getQuantity());
        offer.setUnit(request.getUnit().trim());
        offer.setArea(request.getArea().trim());
        offer.setAvailableFrom(request.getAvailableFrom());
        offer.setAvailableUntil(request.getAvailableUntil());
        offer.setStatus(OfferStatus.AVAILABLE);

        ResourceOffer saved = offerRepository.save(offer);

        auditService.recordUserAction(
                null,
                actorEmail,
                ENTITY_OFFER,
                saved.getId(),
                "OFFER_CREATED",
                "Created " + saved.getCategory() + " offer of "
                        + saved.getQuantity() + " " + saved.getUnit() + " in " + saved.getArea());

        return toResponseDTO(saved);
    }

    @Transactional(readOnly = true)
    public PagedResponseDTO<ResourceOfferResponseDTO> getMyOffers(
            Long partnerId,
            ResourceCategory category,
            OfferStatus status,
            String area,
            String keyword,
            LocalDateTime availableFrom,
            LocalDateTime availableUntil,
            int page,
            int size,
            String sortBy,
            String sortDir) {
        Pageable pageable = buildPageable(page, size, sortBy, sortDir);
        LocalDateTime now = LocalDateTime.now();

        Specification<ResourceOffer> spec = ResourceOfferSpecifications.forPartnerSearch(
                partnerId, category, status, area, keyword, availableFrom, availableUntil, now);

        Page<ResourceOffer> resultPage = offerRepository.findAll(spec, pageable);
        List<ResourceOfferResponseDTO> content = resultPage.getContent().stream()
                .map(this::toResponseDTO)
                .toList();

        return new PagedResponseDTO<>(
                content,
                resultPage.getNumber(),
                resultPage.getSize(),
                resultPage.getTotalElements(),
                resultPage.getTotalPages(),
                resultPage.isFirst(),
                resultPage.isLast());
    }

    @Transactional(readOnly = true)
    public ResourceOfferResponseDTO getOfferById(Long id, Long partnerId) {
        ResourceOffer offer = offerRepository.findByIdAndPartner_Id(id, partnerId)
                .orElseThrow(() -> new ResourceNotFoundException("Resource offer not found"));
        return toResponseDTO(offer);
    }

    @Transactional
    public ResourceOfferResponseDTO updateQuantity(
            Long id,
            Long partnerId,
            ResourceQuantityUpdateDTO request,
            String actorEmail) {
        ResourceOffer offer = findOwnedOfferForUpdate(id, partnerId);
        validateOfferForModification(offer);

        BigDecimal committedQuantity = offer.getQuantity().subtract(offer.getAvailableQuantity());
        BigDecimal newQuantity = request.getQuantity();

        if (newQuantity.compareTo(committedQuantity) < 0) {
            throw new InsufficientQuantityException(
                    "Quantity cannot be less than already committed quantity (" + committedQuantity + ")");
        }

        BigDecimal newAvailableQuantity = newQuantity.subtract(committedQuantity);
        BigDecimal previousQuantity = offer.getQuantity();

        offer.setQuantity(newQuantity);
        offer.setAvailableQuantity(newAvailableQuantity);
        offer.setStatus(recalculateStatus(newAvailableQuantity, committedQuantity));

        ResourceOffer saved = offerRepository.save(offer);

        auditService.recordUserAction(
                null,
                actorEmail,
                ENTITY_OFFER,
                saved.getId(),
                "OFFER_QUANTITY_UPDATED",
                "Updated offer quantity from " + previousQuantity + " to " + newQuantity
                        + " " + saved.getUnit() + " (available: " + newAvailableQuantity + ")");

        return toResponseDTO(saved);
    }

    @Transactional
    public ResourceOfferResponseDTO cancelOffer(
            Long id,
            Long partnerId,
            String actorEmail) {
        ResourceOffer offer = findOwnedOfferForUpdate(id, partnerId);

        if (offer.getStatus() == OfferStatus.CANCELLED) {
            return toResponseDTO(offer);
        }

        validateOfferForModification(offer);

        BigDecimal committedQuantity = offer.getQuantity().subtract(offer.getAvailableQuantity());
        if (committedQuantity.signum() > 0) {
            throw new InvalidStateTransitionException(
                    "Cannot cancel an offer with committed resources (" + committedQuantity + ")");
        }

        offer.setStatus(OfferStatus.CANCELLED);
        ResourceOffer saved = offerRepository.save(offer);

        auditService.recordUserAction(
                null,
                actorEmail,
                ENTITY_OFFER,
                saved.getId(),
                "OFFER_CANCELLED",
                "Cancelled offer #" + saved.getId() + " (" + saved.getCategory() + ")");

        return toResponseDTO(saved);
    }

    @Transactional
    public int expireElapsedOffers() {
        LocalDateTime now = LocalDateTime.now();
        List<ResourceOffer> candidates = offerRepository.findExpiredCandidateOffers(now);
        int count = 0;
        for (ResourceOffer offer : candidates) {
            offer.setStatus(OfferStatus.EXPIRED);
            offerRepository.save(offer);
            auditService.recordSystemAction(
                    ENTITY_OFFER,
                    offer.getId(),
                    "OFFER_EXPIRED",
                    "Offer #" + offer.getId() + " expired automatically after availability window ended");
            count++;
        }
        return count;
    }

    @Transactional(readOnly = true)
    public PagedResponseDTO<CoordinatorOfferResponseDTO> getCoordinatorCatalogue(
            ResourceCategory category,
            String area,
            String keyword,
            int page,
            int size,
            String sortBy,
            String sortDir) {
        Pageable pageable = buildPageable(page, size, sortBy, sortDir);
        LocalDateTime now = LocalDateTime.now();

        Specification<ResourceOffer> spec = ResourceOfferSpecifications.eligibleForCoordinator(
                category, area, keyword, now);
        Page<ResourceOffer> resultPage = offerRepository.findAll(spec, pageable);

        List<CoordinatorOfferResponseDTO> content = resultPage.getContent().stream()
                .map(this::toCoordinatorDTO)
                .toList();

        return new PagedResponseDTO<>(
                content,
                resultPage.getNumber(),
                resultPage.getSize(),
                resultPage.getTotalElements(),
                resultPage.getTotalPages(),
                resultPage.isFirst(),
                resultPage.isLast());
    }

    @Override
    @Transactional
    public ResourceOfferResponseDTO reserveQuantity(
            Long offerId,
            BigDecimal amount,
            String coordinatorEmail) {
        if (amount == null || amount.signum() <= 0) {
            throw new BadRequestException("Allocation amount must be positive");
        }
        ResourceOffer offer = offerRepository.findByIdForAllocation(offerId)
                .orElseThrow(() -> new ResourceNotFoundException("Resource offer not found"));

        if (offer.getPartner().getVerificationStatus() != VerificationStatus.VERIFIED) {
            throw new ForbiddenOperationException("Cannot allocate from an unverified partner");
        }
        if (offer.getStatus() == OfferStatus.CANCELLED) {
            throw new InvalidStateTransitionException("Cannot allocate a cancelled offer");
        }
        LocalDateTime now = LocalDateTime.now();
        if (offer.getStatus() == OfferStatus.EXPIRED || !offer.getAvailableUntil().isAfter(now)) {
            throw new InvalidStateTransitionException("Cannot allocate an expired offer");
        }
        if (now.isBefore(offer.getAvailableFrom())) {
            throw new InvalidStateTransitionException("Offer is not yet within its availability window");
        }
        if (offer.getAvailableQuantity().compareTo(amount) < 0) {
            throw new InsufficientQuantityException(
                    "Requested amount (" + amount + ") exceeds available quantity (" + offer.getAvailableQuantity() + ")");
        }

        BigDecimal newAvailable = offer.getAvailableQuantity().subtract(amount);
        BigDecimal committed = offer.getQuantity().subtract(newAvailable);
        offer.setAvailableQuantity(newAvailable);
        offer.setStatus(recalculateStatus(newAvailable, committed));

        ResourceOffer saved = offerRepository.save(offer);
        auditService.recordUserAction(
                null,
                coordinatorEmail,
                ENTITY_OFFER,
                saved.getId(),
                "OFFER_ALLOCATED",
                "Reserved " + amount + " " + saved.getUnit() + " from offer #" + saved.getId());
        return toResponseDTO(saved);
    }

    @Override
    @Transactional
    public ResourceOfferResponseDTO releaseQuantity(
            Long offerId,
            BigDecimal amount,
            String actorEmail) {
        if (amount == null || amount.signum() <= 0) {
            throw new BadRequestException("Release amount must be positive");
        }
        ResourceOffer offer = offerRepository.findByIdForAllocation(offerId)
                .orElseThrow(() -> new ResourceNotFoundException("Resource offer not found"));

        BigDecimal newAvailable = offer.getAvailableQuantity().add(amount);
        if (newAvailable.compareTo(offer.getQuantity()) > 0) {
            throw new InsufficientQuantityException("Released quantity exceeds total offer quantity");
        }

        BigDecimal committed = offer.getQuantity().subtract(newAvailable);
        offer.setAvailableQuantity(newAvailable);
        if (offer.getStatus() != OfferStatus.CANCELLED && offer.getStatus() != OfferStatus.EXPIRED) {
            offer.setStatus(recalculateStatus(newAvailable, committed));
        }

        ResourceOffer saved = offerRepository.save(offer);
        auditService.recordUserAction(
                null,
                actorEmail,
                ENTITY_OFFER,
                saved.getId(),
                "OFFER_ALLOCATION_RELEASED",
                "Released " + amount + " " + saved.getUnit() + " back to offer #" + saved.getId());
        return toResponseDTO(saved);
    }

    private ResourceOffer findOwnedOfferForUpdate(Long id, Long partnerId) {
        return offerRepository.findForUpdate(id, partnerId)
                .orElseThrow(() -> new ResourceNotFoundException("Resource offer not found"));
    }

    private void validateOfferForModification(ResourceOffer offer) {
        if (offer.getStatus() == OfferStatus.CANCELLED) {
            throw new InvalidStateTransitionException("Resource offer is cancelled");
        }
        if (offer.getStatus() == OfferStatus.EXPIRED
                || !offer.getAvailableUntil().isAfter(LocalDateTime.now())) {
            throw new InvalidStateTransitionException("Resource offer has expired");
        }
    }

    private OfferStatus recalculateStatus(BigDecimal availableQuantity, BigDecimal committedQuantity) {
        if (availableQuantity.signum() == 0) {
            return OfferStatus.FULLY_ALLOCATED;
        }
        if (committedQuantity.signum() > 0) {
            return OfferStatus.PARTIALLY_ALLOCATED;
        }
        return OfferStatus.AVAILABLE;
    }

    private Pageable buildPageable(int page, int size, String sortBy, String sortDir) {
        if (page < 0) {
            throw new BadRequestException("Page index must be zero or positive");
        }
        if (size < 1 || size > MAX_PAGE_SIZE) {
            throw new BadRequestException("Page size must be between 1 and " + MAX_PAGE_SIZE);
        }
        String resolvedSort = (sortBy != null && ALLOWED_SORT_FIELDS.contains(sortBy))
                ? sortBy
                : "createdAt";
        Sort.Direction direction = "asc".equalsIgnoreCase(sortDir)
                ? Sort.Direction.ASC
                : Sort.Direction.DESC;
        return PageRequest.of(page, size, Sort.by(direction, resolvedSort));
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    public ResourceOfferResponseDTO toResponseDTO(ResourceOffer offer) {
        ResourceOfferResponseDTO response = new ResourceOfferResponseDTO();
        response.setId(offer.getId());
        response.setPartnerId(offer.getPartner().getId());
        response.setPartnerName(offer.getPartner().getName());
        response.setCategory(offer.getCategory());
        response.setTitle(offer.getTitle());
        response.setDescription(offer.getDescription());
        response.setQuantity(offer.getQuantity());
        response.setAvailableQuantity(offer.getAvailableQuantity());
        response.setCommittedQuantity(offer.getQuantity().subtract(offer.getAvailableQuantity()));
        response.setUnit(offer.getUnit());
        response.setArea(offer.getArea());
        response.setAvailableFrom(offer.getAvailableFrom());
        response.setAvailableUntil(offer.getAvailableUntil());

        OfferStatus effectiveStatus = offer.getStatus();
        if ((effectiveStatus == OfferStatus.AVAILABLE || effectiveStatus == OfferStatus.PARTIALLY_ALLOCATED)
                && !offer.getAvailableUntil().isAfter(LocalDateTime.now())) {
            effectiveStatus = OfferStatus.EXPIRED;
        }
        response.setStatus(effectiveStatus);
        response.setCreatedAt(offer.getCreatedAt());
        response.setUpdatedAt(offer.getUpdatedAt());
        return response;
    }

    private CoordinatorOfferResponseDTO toCoordinatorDTO(ResourceOffer offer) {
        CoordinatorOfferResponseDTO dto = new CoordinatorOfferResponseDTO();
        dto.setOfferId(offer.getId());
        dto.setPartnerId(offer.getPartner().getId());
        dto.setPartnerName(offer.getPartner().getName());
        dto.setPartnerServiceArea(offer.getPartner().getServiceArea());
        dto.setCategory(offer.getCategory());
        dto.setTitle(offer.getTitle());
        dto.setDescription(offer.getDescription());
        dto.setAvailableQuantity(offer.getAvailableQuantity());
        dto.setUnit(offer.getUnit());
        dto.setArea(offer.getArea());
        dto.setAvailableFrom(offer.getAvailableFrom());
        dto.setAvailableUntil(offer.getAvailableUntil());
        dto.setStatus(offer.getStatus());
        return dto;
    }
}
