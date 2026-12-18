package com.relieflink.services;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.relieflink.dto.CoordinatorDashboardDTO;
import com.relieflink.repos.*;

@Service
@Transactional(readOnly = true)
public class CoordinatorDashboardService {

    @Autowired
    private AidNeedRepo needRepo;

    @Autowired
    private ResourceOfferRepo offerRepo;

    @Autowired
    private AllocationRepo allocationRepo;

    @Autowired
    private DispatchTaskRepo dispatchRepo;

    @Autowired
    private DeliveryProofRepo proofRepo;

    public CoordinatorDashboardDTO getDashboard() {

        LocalDateTime now = LocalDateTime.now();

        long totalNeeds = needRepo.countByStatusIn(
            List.of(
                "OPEN",
                "PARTIALLY_FULFILLED",
                "FULFILLED",
                "EXPIRED"
            )
        );

        long openNeeds =
            needRepo.countByStatusAndValidUntilAfter(
                "OPEN", now
            );

        long availableOffers =
            offerRepo.countAvailableOffers(now);

        long allocatedResources =
            allocationRepo.countByStatusIn(
                List.of("RESERVED", "DISPATCHED")
            );

        long overdueTasks =
            dispatchRepo
            .countByPlannedAtBeforeAndStatusIn(
                now,
                List.of(
                    "ASSIGNED",
                    "ACCEPTED",
                    "PICKED_UP"
                )
            );

        long fulfilledNeeds =
            needRepo.countByStatus("FULFILLED");

        long partiallyFulfilledNeeds =
            needRepo.countByStatus(
                "PARTIALLY_FULFILLED"
            );

        long verifiedDeliveries =
            proofRepo
            .countByConfirmedAtIsNotNullAndDispatchStatus(
                "CONFIRMED"
            );

        double fulfilmentRate = 0;

        if (totalNeeds > 0) {

            fulfilmentRate =
                fulfilledNeeds * 100.0 / totalNeeds;

            fulfilmentRate =
                Math.round(fulfilmentRate * 100.0)
                / 100.0;
        }

        return new CoordinatorDashboardDTO(
            totalNeeds,
            openNeeds,
            availableOffers,
            allocatedResources,
            overdueTasks,
            fulfilledNeeds,
            partiallyFulfilledNeeds,
            verifiedDeliveries,
            fulfilmentRate
        );
    }
}