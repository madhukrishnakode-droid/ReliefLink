package com.sample.reliefLink.partner.service;


import java.time.LocalDateTime;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import com.sample.reliefLink.partner.dto.PartnerDashboardResponseDTO;
import com.sample.reliefLink.partner.entity.PartnerOrganization;
import com.sample.reliefLink.partner.repository.PartnerRepository;

import com.sample.reliefLink.offer.entity.ResourceOffer;
import com.sample.reliefLink.offer.enums.OfferStatus;
import com.sample.reliefLink.offer.repository.ResourceOfferRepository;

@Service
public class PartnerDashboardService {

    private final PartnerRepository partnerRepository;
    private final ResourceOfferRepository offerRepository;

    public PartnerDashboardService(
            PartnerRepository partnerRepository,
            ResourceOfferRepository offerRepository) {

        this.partnerRepository = partnerRepository;
        this.offerRepository = offerRepository;
    }

    @Transactional(readOnly = true)
    public PartnerDashboardResponseDTO getDashboard(
            Long partnerId) {

        // 1. Find partner organization

        PartnerOrganization partner = partnerRepository
                .findById(partnerId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Partner organization not found"));

        // 2. Retrieve all offers belonging to the partner

        List<ResourceOffer> offers =
                offerRepository.findByPartner_Id(partnerId);

        // 3. Initialize counters

        long activeOffers = 0;
        long cancelledOffers = 0;
        long expiredOffers = 0;
        long partiallyAllocatedOffers = 0;
        long fullyAllocatedOffers = 0;

        LocalDateTime now = LocalDateTime.now();

        // 4. Calculate resource statistics

        for (ResourceOffer offer : offers) {

            OfferStatus status = offer.getStatus();

            if (status == OfferStatus.CANCELLED) {

                cancelledOffers++;

            } else if (status == OfferStatus.FULLY_ALLOCATED) {

                fullyAllocatedOffers++;

            } else if (status == OfferStatus.EXPIRED
                    || !offer.getAvailableUntil().isAfter(now)) {

                expiredOffers++;

            } else if (status == OfferStatus.PARTIALLY_ALLOCATED) {

                partiallyAllocatedOffers++;

            } else if (status == OfferStatus.AVAILABLE) {

                activeOffers++;
            }
        }

        // 5. Prepare dashboard response

        PartnerDashboardResponseDTO response =
                new PartnerDashboardResponseDTO();

        response.setPartnerId(partner.getId());
        response.setPartnerName(partner.getName());

        response.setVerificationStatus(
                partner.getVerificationStatus().name());

        response.setServiceArea(partner.getServiceArea());

        response.setTotalOffers(offers.size());
        response.setActiveOffers(activeOffers);
        response.setCancelledOffers(cancelledOffers);
        response.setExpiredOffers(expiredOffers);

        response.setPartiallyAllocatedOffers(
                partiallyAllocatedOffers);

        response.setFullyAllocatedOffers(
                fullyAllocatedOffers);

        return response;
    }
}
