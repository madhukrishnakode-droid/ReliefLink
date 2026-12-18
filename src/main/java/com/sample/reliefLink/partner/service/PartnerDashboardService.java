package com.sample.reliefLink.partner.service;

import com.sample.reliefLink.exception.ResourceNotFoundException;
import com.sample.reliefLink.offer.dto.ResourceOfferResponseDTO;
import com.sample.reliefLink.offer.enums.OfferStatus;
import com.sample.reliefLink.offer.repository.ResourceOfferRepository;
import com.sample.reliefLink.offer.service.ResourceOfferService;
import com.sample.reliefLink.partner.dto.PartnerDashboardResponseDTO;
import com.sample.reliefLink.partner.entity.PartnerOrganization;
import com.sample.reliefLink.partner.repository.PartnerRepository;
import com.sample.reliefLink.request.entity.ResourceDonation;
import com.sample.reliefLink.request.enums.DonationStatus;
import com.sample.reliefLink.request.repository.ResourceDonationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class PartnerDashboardService {

    private static final int EXPIRATION_ALERT_HOURS = 72;

    private final PartnerRepository partnerRepository;
    private final ResourceOfferRepository offerRepository;
    private final ResourceOfferService offerService;
    private final ResourceDonationRepository donationRepository;

    public PartnerDashboardService(
            PartnerRepository partnerRepository,
            ResourceOfferRepository offerRepository,
            ResourceOfferService offerService,
            ResourceDonationRepository donationRepository) {
        this.partnerRepository = partnerRepository;
        this.offerRepository = offerRepository;
        this.offerService = offerService;
        this.donationRepository = donationRepository;
    }

    @Transactional(readOnly = true)
    public PartnerDashboardResponseDTO getDashboard(Long partnerId) {
        PartnerOrganization partner = partnerRepository.findById(partnerId)
                .orElseThrow(() -> new ResourceNotFoundException("Partner organization not found"));

        LocalDateTime now = LocalDateTime.now();
        LocalDateTime alertWindowEnd = now.plusHours(EXPIRATION_ALERT_HOURS);

        long totalOffers = offerRepository.countByPartner_Id(partnerId);
        long activeOffers = offerRepository.countUnexpiredByPartnerAndStatus(
                partnerId, OfferStatus.AVAILABLE, now);
        long partiallyAllocatedOffers = offerRepository.countUnexpiredByPartnerAndStatus(
                partnerId, OfferStatus.PARTIALLY_ALLOCATED, now);
        long fullyAllocatedOffers = offerRepository.countByPartner_IdAndStatus(
                partnerId, OfferStatus.FULLY_ALLOCATED);
        long cancelledOffers = offerRepository.countByPartner_IdAndStatus(
                partnerId, OfferStatus.CANCELLED);
        long expiredOffers = offerRepository.countEffectiveExpiredByPartner(partnerId, now);

        List<ResourceOfferResponseDTO> recentOffers = offerRepository
                .findTop5ByPartner_IdOrderByCreatedAtDesc(partnerId)
                .stream()
                .map(offerService::toResponseDTO)
                .toList();

        List<ResourceOfferResponseDTO> upcomingExpirations = offerRepository
                .findUpcomingExpirations(partnerId, now, alertWindowEnd)
                .stream()
                .map(offerService::toResponseDTO)
                .toList();

        PartnerDashboardResponseDTO response = new PartnerDashboardResponseDTO();
        response.setPartnerId(partner.getId());
        response.setPartnerName(partner.getName());
        response.setVerificationStatus(partner.getVerificationStatus().name());
        response.setServiceArea(partner.getServiceArea());
        response.setRejectionReason(partner.getRejectionReason());

        response.setTotalOffers(totalOffers);
        response.setActiveOffers(activeOffers);
        response.setCancelledOffers(cancelledOffers);
        response.setExpiredOffers(expiredOffers);
        response.setPartiallyAllocatedOffers(partiallyAllocatedOffers);
        response.setFullyAllocatedOffers(fullyAllocatedOffers);
        response.setRecentOffers(recentOffers);
        response.setUpcomingExpirations(upcomingExpirations);
        List<ResourceDonation> partnerDonations = donationRepository.findByPartner_IdOrderByCreatedAtDesc(partnerId);
        long totalDonations = partnerDonations.size();
        long pendingDispatches = partnerDonations.stream()
                .filter(d -> d.getStatus() == DonationStatus.PLEDGED || d.getStatus() == DonationStatus.DISPATCHED)
                .count();
        long completedDeliveries = partnerDonations.stream()
                .filter(d -> d.getStatus() == DonationStatus.DISTRIBUTED)
                .count();

        response.setIntegrationMetrics(new PartnerDashboardResponseDTO.IntegrationMetricsDTO(
                true,
                true,
                totalDonations,
                pendingDispatches,
                completedDeliveries,
                "Live totals from partner donations and coordinator distribution proofs."));

        return response;
    }
}
