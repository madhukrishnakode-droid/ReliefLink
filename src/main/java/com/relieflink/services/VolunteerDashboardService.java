package com.relieflink.services;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

import com.relieflink.dto.VolunteerDashboardDTO;
import com.relieflink.models.User;
import com.relieflink.repos.*;

@Service
@Transactional(readOnly = true)
public class VolunteerDashboardService {

    @Autowired
    private UserRepo userRepo;

    @Autowired
    private DispatchTaskRepo dispatchRepo;

    @Autowired
    private DeliveryProofRepo proofRepo;

    public VolunteerDashboardDTO getDashboard(
            String email) {

        User user = userRepo.findByEmail(email)
            .orElseThrow(() ->
                new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Volunteer not found"
                )
            );

        Long volunteerId = user.getId();

        long totalTasks =
            dispatchRepo.countByVolunteerId(
                volunteerId
            );

        long assignedTasks =
            dispatchRepo.countByVolunteerIdAndStatus(
                volunteerId, "ASSIGNED"
            );

        long acceptedTasks =
            dispatchRepo.countByVolunteerIdAndStatus(
                volunteerId, "ACCEPTED"
            );

        long pickedUpTasks =
            dispatchRepo.countByVolunteerIdAndStatus(
                volunteerId, "PICKED_UP"
            );

        long deliveredTasks =
            dispatchRepo.countByVolunteerIdAndStatus(
                volunteerId, "DELIVERED"
            );

        long confirmedTasks =
            proofRepo
            .countByDispatchVolunteerIdAndConfirmedAtIsNotNullAndDispatchStatus(
                volunteerId, "CONFIRMED"
            );

        long overdueTasks =
            dispatchRepo
            .countByVolunteerIdAndPlannedAtBeforeAndStatusIn(
                volunteerId,
                LocalDateTime.now(),
                List.of(
                    "ASSIGNED",
                    "ACCEPTED",
                    "PICKED_UP"
                )
            );

        return new VolunteerDashboardDTO(
            totalTasks,
            assignedTasks,
            acceptedTasks,
            pickedUpTasks,
            deliveredTasks,
            confirmedTasks,
            overdueTasks
        );
    }
}