package com.sample.reliefLink.offer.service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import com.sample.reliefLink.offer.dto.ResourceOfferRequestDTO;
import com.sample.reliefLink.offer.dto.ResourceOfferResponseDTO;
import com.sample.reliefLink.offer.dto.ResourceQuantityUpdateDTO;
import com.sample.reliefLink.offer.entity.ResourceOffer;
import com.sample.reliefLink.offer.enums.OfferStatus;
import com.sample.reliefLink.offer.repository.ResourceOfferRepository;

import com.sample.reliefLink.partner.entity.PartnerOrganization;
import com.sample.reliefLink.partner.enums.VerificationStatus;
import com.sample.reliefLink.partner.repository.PartnerRepository;

@Service
public class ResourceOfferService {

    private final ResourceOfferRepository offerRepository;
    private final PartnerRepository partnerRepository;

    public ResourceOfferService(
            ResourceOfferRepository offerRepository,
            PartnerRepository partnerRepository) {

        this.offerRepository = offerRepository;
        this.partnerRepository = partnerRepository;
    }

    // 1. CREATE RESOURCE OFFER

    @Transactional
    public ResourceOfferResponseDTO createOffer(
            Long partnerId,
            ResourceOfferRequestDTO request) {

        PartnerOrganization partner = partnerRepository
                .findById(partnerId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Partner organization not found"));

        if (partner.getVerificationStatus()
                != VerificationStatus.VERIFIED) {

            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Only verified partners can publish resources");
        }

        if (!request.getAvailableUntil()
                .isAfter(request.getAvailableFrom())) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "End time must be after start time");
        }

        ResourceOffer offer = new ResourceOffer();

        offer.setPartner(partner);
        offer.setCategory(request.getCategory());
        offer.setQuantity(request.getQuantity());
        offer.setAvailableQuantity(request.getQuantity());
        offer.setUnit(request.getUnit());
        offer.setArea(request.getArea());
        offer.setAvailableFrom(request.getAvailableFrom());
        offer.setAvailableUntil(request.getAvailableUntil());
        offer.setStatus(OfferStatus.AVAILABLE);

        return mapToResponse(offerRepository.save(offer));
    }

    // 2. GET ALL RESOURCES OF A PARTNER

    @Transactional(readOnly = true)
    public List<ResourceOfferResponseDTO> getMyOffers(
            Long partnerId) {

        return offerRepository.findByPartner_Id(partnerId)
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    // 3. GET INDIVIDUAL RESOURCE OFFER

    @Transactional(readOnly = true)
    public ResourceOfferResponseDTO getOfferById(
            Long id, Long partnerId) {

        ResourceOffer offer = offerRepository
                .findByIdAndPartner_Id(id, partnerId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Resource offer not found"));

        return mapToResponse(offer);
    }

    // 4. UPDATE RESOURCE QUANTITY

    @Transactional
    public ResourceOfferResponseDTO updateQuantity(
            Long id,
            Long partnerId,
            ResourceQuantityUpdateDTO request) {

        ResourceOffer offer = findOwnedOfferForUpdate(
                id, partnerId);

        validateOfferForModification(offer);

        BigDecimal allocatedQuantity = offer.getQuantity()
                .subtract(offer.getAvailableQuantity());

        BigDecimal newQuantity = request.getQuantity();

        if (newQuantity.compareTo(allocatedQuantity) < 0) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Quantity cannot be less than allocated quantity");
        }

        BigDecimal newAvailableQuantity = newQuantity
                .subtract(allocatedQuantity);

        offer.setQuantity(newQuantity);
        offer.setAvailableQuantity(newAvailableQuantity);

        if (newAvailableQuantity.signum() == 0) {

            offer.setStatus(OfferStatus.FULLY_ALLOCATED);

        } else if (allocatedQuantity.signum() > 0) {

            offer.setStatus(OfferStatus.PARTIALLY_ALLOCATED);

        } else {

            offer.setStatus(OfferStatus.AVAILABLE);
        }

        return mapToResponse(offerRepository.save(offer));
    }

    // 5. CANCEL RESOURCE OFFER

    @Transactional
    public ResourceOfferResponseDTO cancelOffer(
            Long id, Long partnerId) {

        ResourceOffer offer = findOwnedOfferForUpdate(
                id, partnerId);

        if (offer.getStatus() == OfferStatus.CANCELLED) {

            return mapToResponse(offer);
        }

        validateOfferForModification(offer);

        BigDecimal allocatedQuantity = offer.getQuantity()
                .subtract(offer.getAvailableQuantity());

        if (allocatedQuantity.signum() > 0) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Cannot cancel an offer with allocated resources");
        }

        offer.setStatus(OfferStatus.CANCELLED);

        return mapToResponse(offerRepository.save(offer));
    }

    // FIND AND LOCK AN OWNED RESOURCE

    private ResourceOffer findOwnedOfferForUpdate(
            Long id, Long partnerId) {

        return offerRepository.findForUpdate(id, partnerId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Resource offer not found"));
    }

    // VALIDATE BEFORE MODIFYING AN OFFER

    private void validateOfferForModification(
            ResourceOffer offer) {

        if (offer.getStatus() == OfferStatus.CANCELLED) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Resource offer is cancelled");
        }

        if (offer.getStatus() == OfferStatus.EXPIRED
                || !offer.getAvailableUntil()
                         .isAfter(LocalDateTime.now())) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Resource offer has expired");
        }
    }

    // CONVERT ENTITY INTO RESPONSE DTO

    private ResourceOfferResponseDTO mapToResponse(
            ResourceOffer offer) {

        ResourceOfferResponseDTO response =
                new ResourceOfferResponseDTO();

        response.setId(offer.getId());
        response.setPartnerId(offer.getPartner().getId());
        response.setPartnerName(offer.getPartner().getName());
        response.setCategory(offer.getCategory());
        response.setQuantity(offer.getQuantity());
        response.setAvailableQuantity(
                offer.getAvailableQuantity());
        response.setUnit(offer.getUnit());
        response.setArea(offer.getArea());
        response.setAvailableFrom(offer.getAvailableFrom());
        response.setAvailableUntil(offer.getAvailableUntil());
        response.setStatus(offer.getStatus());
        response.setCreatedAt(offer.getCreatedAt());

        return response;
    }
}