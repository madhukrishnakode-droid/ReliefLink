package com.relieflink.services;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

import com.relieflink.dto.PartnerDashboardDTO;
import com.relieflink.models.PartnerOrganization;
import com.relieflink.repos.*;

@Service
@Transactional(readOnly = true)
public class PartnerDashboardService {

    @Autowired
    private PartnerRepo partnerRepo;

    @Autowired
    private ResourceOfferRepo offerRepo;

    @Autowired
    private AllocationRepo allocationRepo;

    public PartnerDashboardDTO getDashboard(
            String email) {

        PartnerOrganization partner =
            partnerRepo.findByUserEmail(email)
            .orElseThrow(() ->
                new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Partner profile not found"
                )
            );

        Long partnerId = partner.getId();

        long totalOffers =
            offerRepo.countByPartnerId(partnerId);

        long availableOffers =
            offerRepo.countAvailablePartnerOffers(
                partnerId,
                LocalDateTime.now()
            );

        long totalAllocations =
            allocationRepo.countByOfferPartnerId(
                partnerId
            );

        long activeAllocations =
            allocationRepo
            .countByOfferPartnerIdAndStatusIn(
                partnerId,
                List.of("RESERVED", "DISPATCHED")
            );

        long completedAllocations =
            allocationRepo
            .countByOfferPartnerIdAndStatus(
                partnerId,
                "COMPLETED"
            );

        return new PartnerDashboardDTO(
            partner.getVerificationStatus(),
            totalOffers,
            availableOffers,
            totalAllocations,
            activeAllocations,
            completedAllocations
        );
    }
}