package com.relieflink.services;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.relieflink.dto.NotificationDTO;
import com.relieflink.models.*;
import com.relieflink.repos.*;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class NotificationService {

    private final UserRepo userRepo;
    private final PartnerRepo partnerRepo;
    private final ResourceOfferRepo offerRepo;
    private final DispatchTaskRepo dispatchRepo;

    public List<NotificationDTO> getNotifications(
            String email) {

        User user = userRepo.findByEmail(email)
            .orElseThrow(() ->
                new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "User not found"
                )
            );

        List<NotificationDTO> notifications =
            new ArrayList<>();

        LocalDateTime now = LocalDateTime.now();

        switch (user.getRole()) {

            case "COORDINATOR":

                List<DispatchTask> overdueTasks =
                    dispatchRepo
                    .findByPlannedAtBeforeAndStatusIn(
                        now,
                        List.of(
                            "ASSIGNED",
                            "ACCEPTED",
                            "PICKED_UP"
                        )
                    );

                for (DispatchTask task : overdueTasks) {

                    notifications.add(
                        new NotificationDTO(
                            "OVERDUE_TASK",
                            "Dispatch #" + task.getId()
                                + " is overdue",
                            "HIGH",
                            task.getId()
                        )
                    );
                }

                break;

            case "PARTNER":

                PartnerOrganization partner =
                    partnerRepo.findByUserEmail(email)
                        .orElse(null);

                if (partner == null) {

                    notifications.add(
                        new NotificationDTO(
                            "PROFILE",
                            "Complete organization registration",
                            "MEDIUM",
                            null
                        )
                    );

                    break;
                }

                if (!"VERIFIED".equals(
                        partner.getVerificationStatus())) {

                    notifications.add(
                        new NotificationDTO(
                            "VERIFICATION",
                            "Verification status: "
                                + partner.getVerificationStatus(),
                            "MEDIUM",
                            partner.getId()
                        )
                    );
                }

                List<ResourceOffer> expiringOffers =
                    offerRepo
                    .findByPartnerIdAndStatusAndAvailableUntilBetween(
                        partner.getId(),
                        "AVAILABLE",
                        now,
                        now.plusDays(1)
                    );

                for (ResourceOffer offer : expiringOffers) {

                    notifications.add(
                        new NotificationDTO(
                            "OFFER_EXPIRY",
                            offer.getResourceName()
                                + " expires within 24 hours",
                            "MEDIUM",
                            offer.getId()
                        )
                    );
                }

                break;

            case "VOLUNTEER":

                List<DispatchTask> assignedTasks =
                    dispatchRepo.findByVolunteerIdAndStatus(
                        user.getId(),
                        "ASSIGNED"
                    );

                for (DispatchTask task : assignedTasks) {

                    notifications.add(
                        new NotificationDTO(
                            "NEW_ASSIGNMENT",
                            "Dispatch #" + task.getId()
                                + " is awaiting acceptance",
                            "HIGH",
                            task.getId()
                        )
                    );
                }

                break;

            default:

                throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Invalid user role"
                );
        }

        return notifications;
    }
}