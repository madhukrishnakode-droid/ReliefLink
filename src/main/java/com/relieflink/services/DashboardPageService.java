package com.relieflink.services;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.relieflink.dto.*;
import com.relieflink.models.*;
import com.relieflink.repos.*;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class DashboardPageService {

    private final AidNeedRepo needRepo;
    private final ResourceOfferRepo offerRepo;
    private final AllocationRepo allocationRepo;
    private final DispatchTaskRepo dispatchRepo;
    private final PartnerRepo partnerRepo;
    private final UserRepo userRepo;

    // Coordinator: Needs page

    public Page<NeedDTO> getNeeds(
            String status,
            Pageable pageable) {

        if (status == null || status.isBlank()) {

            return needRepo.findAll(pageable)
                           .map(this::mapNeed);
        }

        return needRepo.findByStatus(status, pageable)
                       .map(this::mapNeed);
    }

    // Coordinator: Offers page

    public Page<OfferDTO> getOffers(Pageable pageable) {

        return offerRepo
            .findByStatusAndPartnerVerificationStatus(
                "AVAILABLE",
                "VERIFIED",
                pageable
            )
            .map(this::mapOffer);
    }

    // Coordinator: Allocations page

    public Page<AllocationDTO> getAllocations(
            Pageable pageable) {

        return allocationRepo.findAll(pageable)
                             .map(this::mapAllocation);
    }

    // Coordinator: Overdue tasks

    public Page<DispatchDTO> getOverdueTasks(
            Pageable pageable) {

        return dispatchRepo
            .findByPlannedAtBeforeAndStatusIn(
                LocalDateTime.now(),
                List.of(
                    "ASSIGNED",
                    "ACCEPTED",
                    "PICKED_UP"
                ),
                pageable
            )
            .map(this::mapDispatch);
    }

    // Coordinator: Verified fulfilment

    public Page<NeedDTO> getFulfilledNeeds(
            Pageable pageable) {

        return needRepo
            .findByStatus("FULFILLED", pageable)
            .map(this::mapNeed);
    }

    // Partner: Own offers

    public Page<OfferDTO> getPartnerOffers(
            String email,
            Pageable pageable) {

        Long partnerId = getPartnerId(email);

        return offerRepo
            .findByPartnerId(partnerId, pageable)
            .map(this::mapOffer);
    }

    // Partner: Own allocations

    public Page<AllocationDTO> getPartnerAllocations(
            String email,
            Pageable pageable) {

        Long partnerId = getPartnerId(email);

        return allocationRepo
            .findByOfferPartnerId(partnerId, pageable)
            .map(this::mapAllocation);
    }

    // Volunteer: Own tasks

    public Page<DispatchDTO> getVolunteerTasks(
            String email,
            String status,
            Pageable pageable) {

        Long volunteerId = userRepo.findByEmail(email)
            .orElseThrow(() ->
                new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Volunteer not found"
                )
            )
            .getId();

        if (status == null || status.isBlank()) {

            return dispatchRepo
                .findByVolunteerId(
                    volunteerId,
                    pageable
                )
                .map(this::mapDispatch);
        }

        return dispatchRepo
            .findByVolunteerIdAndStatus(
                volunteerId,
                status,
                pageable
            )
            .map(this::mapDispatch);
    }

    private Long getPartnerId(String email) {

        return partnerRepo.findByUserEmail(email)
            .orElseThrow(() ->
                new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Partner profile not found"
                )
            )
            .getId();
    }

    // Entity to DTO conversion

    private NeedDTO mapNeed(AidNeed need) {

        return new NeedDTO(
            need.getId(),
            need.getCategory(),
            need.getQuantity(),
            need.getUnit(),
            need.getUrgency(),
            need.getArea(),
            need.getStatus(),
            need.getValidUntil()
        );
    }

    private OfferDTO mapOffer(ResourceOffer offer) {

        return new OfferDTO(
            offer.getId(),
            offer.getPartner().getName(),
            offer.getResourceName(),
            offer.getCategory(),
            offer.getQuantity(),
            offer.getUnit(),
            offer.getArea(),
            offer.getStatus(),
            offer.getAvailableUntil()
        );
    }

    private AllocationDTO mapAllocation(
            Allocation allocation) {

        return new AllocationDTO(
            allocation.getId(),
            allocation.getNeed().getId(),
            allocation.getOffer().getId(),
            allocation.getNeed().getCategory(),
            allocation.getAllocatedQty(),
            allocation.getOffer().getUnit(),
            allocation.getStatus(),
            allocation.getCreatedAt()
        );
    }

    private DispatchDTO mapDispatch(DispatchTask task) {

        Allocation allocation = task.getAllocation();

        return new DispatchDTO(
            task.getId(),
            allocation.getId(),
            allocation.getOffer().getResourceName(),
            allocation.getAllocatedQty(),
            allocation.getOffer().getUnit(),
            allocation.getNeed().getArea(),
            task.getStatus(),
            task.getPlannedAt(),
            task.getPickedUpAt(),
            task.getDeliveredAt()
        );
    }
}