package com.relieflink.service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.relieflink.dto.*;
import com.relieflink.entity.*;
import com.relieflink.enums.*;
import com.relieflink.exception.BusinessException;
import com.relieflink.exception.ResourceNotFoundException;
import com.relieflink.repository.*;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class DispatchService {

    private final DispatchTaskRepository dispatchRepository;

    private final AllocationRepository allocationRepository;

    private final DispatchHistoryRepository historyRepository;

    private final DeliveryProofRepository proofRepository;

    private final VolunteerService volunteerService;


    // 1. Manually assign task
    @Transactional
    public DispatchResponse assignTask(
            String email,
            AssignTaskRequest request) {

        User coordinator = volunteerService.requireRole(
                email, Role.COORDINATOR);

        Allocation allocation = allocationRepository
                .findById(request.allocationId())
                .orElseThrow(() ->
                    new ResourceNotFoundException(
                        "Allocation not found"
                    )
                );

        if (allocation.getStatus()
                != AllocationStatus.CONFIRMED) {

            throw new BusinessException(
                "Allocation must be confirmed"
            );
        }

        if (allocation.getAllocatedQuantity() == null
                || allocation.getAllocatedQuantity()
                    .signum() <= 0) {

            throw new BusinessException(
                "Allocation quantity must be positive",
                HttpStatus.UNPROCESSABLE_ENTITY
            );
        }

        if (dispatchRepository.existsByAllocationId(
                allocation.getId())) {

            throw new BusinessException(
                "Dispatch already exists for this allocation"
            );
        }

        User volunteer = volunteerService
                .getAvailableVolunteer(
                    request.volunteerId()
                );

        DispatchTask task = new DispatchTask();

        task.setAllocation(allocation);
        task.setVolunteer(volunteer);
        task.setAssignedBy(coordinator);

        task.setPickupLocation(request.pickupLocation());
        task.setDeliveryLocation(request.deliveryLocation());

        task.setPlannedAt(request.plannedAt());
        task.setAssignedAt(LocalDateTime.now());

        task.setStatus(DispatchStatus.ASSIGNED);
        task.setRemarks(request.remarks());

        dispatchRepository.save(task);

        saveHistory(
            task,
            coordinator,
            null,
            DispatchStatus.ASSIGNED,
            "Task manually assigned to volunteer ID "
                + volunteer.getId()
        );

        return toResponse(task);
    }


    // 2. Volunteer views assigned tasks
    public Page<DispatchResponse> getMyTasks(
            String email,
            DispatchStatus status,
            Pageable pageable) {

        User volunteer = volunteerService.requireRole(
                email, Role.VOLUNTEER);

        Page<DispatchTask> tasks;

        if (status == null) {

            tasks = dispatchRepository.findByVolunteerId(
                volunteer.getId(),
                pageable
            );

        } else {

            tasks = dispatchRepository
                    .findByVolunteerIdAndStatus(
                        volunteer.getId(),
                        status,
                        pageable
                    );
        }

        return tasks.map(this::toResponse);
    }


    // 3. Coordinator views own assigned dispatches
    public Page<DispatchResponse> getCoordinatorTasks(
            String email,
            Pageable pageable) {

        User coordinator = volunteerService.requireRole(
                email, Role.COORDINATOR);

        return dispatchRepository
                .findByAssignedById(
                    coordinator.getId(),
                    pageable
                )
                .map(this::toResponse);
    }


    // 4. View individual task
    public DispatchResponse getTask(
            String email,
            Long dispatchId) {

        User user = volunteerService.getActiveUser(email);

        DispatchTask task = findTask(dispatchId);

        checkAccess(user, task);

        return toResponse(task);
    }


    // 5. Volunteer manually updates task status
    @Transactional
    public DispatchResponse updateStatus(
            String email,
            Long dispatchId,
            TaskStatusRequest request) {

        User volunteer = volunteerService.requireRole(
                email, Role.VOLUNTEER);

        DispatchTask task = findTaskForUpdate(dispatchId);

        checkAccess(volunteer, task);

        DispatchStatus previous = task.getStatus();

        DispatchStatus next = request.status();

        validateTransition(previous, next);

        if (next != DispatchStatus.PICKED_UP
                && next != DispatchStatus.DELIVERED
                && request.quantity() != null) {

            throw new BusinessException(
                "Quantity is only allowed for pickup or delivery",
                HttpStatus.UNPROCESSABLE_ENTITY
            );
        }

        switch (next) {

            case ACCEPTED -> {

                task.setAcceptedAt(LocalDateTime.now());
            }

            case DECLINED -> {

                if (request.remarks() == null
                        || request.remarks().isBlank()) {

                    throw new BusinessException(
                        "Decline reason is required",
                        HttpStatus.UNPROCESSABLE_ENTITY
                    );
                }
            }

            case PICKED_UP -> {

                validateQuantity(
                    request.quantity(),
                    task.getAllocation()
                        .getAllocatedQuantity()
                );

                task.setPickupQuantity(request.quantity());

                task.setPickedUpAt(LocalDateTime.now());
            }

            case IN_TRANSIT -> {
                // Status updated manually by volunteer
            }

            case DELIVERED -> {

                validateQuantity(
                    request.quantity(),
                    task.getPickupQuantity()
                );

                task.setDeliveredQuantity(
                    request.quantity()
                );

                task.setDeliveredAt(LocalDateTime.now());
            }

            default -> throw new BusinessException(
                "Volunteer cannot set this status",
                HttpStatus.FORBIDDEN
            );
        }

        task.setStatus(next);
        task.setRemarks(request.remarks());

        dispatchRepository.save(task);

        saveHistory(
            task,
            volunteer,
            previous,
            next,
            request.remarks()
        );

        return toResponse(task);
    }


    // 6. Coordinator manually reassigns declined task
    @Transactional
    public DispatchResponse reassignTask(
            String email,
            Long dispatchId,
            ReassignTaskRequest request) {

        User coordinator = volunteerService.requireRole(
                email, Role.COORDINATOR);

        DispatchTask task = findTaskForUpdate(dispatchId);

        checkAccess(coordinator, task);

        if (task.getStatus() != DispatchStatus.DECLINED) {

            throw new BusinessException(
                "Only declined tasks can be reassigned"
            );
        }

        if (task.getAllocation().getStatus()
                != AllocationStatus.CONFIRMED) {

            throw new BusinessException(
                "Allocation is no longer confirmed"
            );
        }

        User newVolunteer = volunteerService
                .getAvailableVolunteer(
                    request.volunteerId()
                );

        Long previousVolunteerId =
                task.getVolunteer().getId();

        if (previousVolunteerId.equals(
                newVolunteer.getId())) {

            throw new BusinessException(
                "Select a different volunteer"
            );
        }

        task.setVolunteer(newVolunteer);
        task.setAssignedBy(coordinator);

        task.setPlannedAt(request.plannedAt());
        task.setAssignedAt(LocalDateTime.now());

        task.setAcceptedAt(null);
        task.setStatus(DispatchStatus.ASSIGNED);

        task.setRemarks(request.reason());

        dispatchRepository.save(task);

        saveHistory(
            task,
            coordinator,
            DispatchStatus.DECLINED,
            DispatchStatus.ASSIGNED,
            "Reassigned from volunteer ID "
                + previousVolunteerId
                + " to volunteer ID "
                + newVolunteer.getId()
                + ". Reason: " + request.reason()
        );

        return toResponse(task);
    }


    // 7. Coordinator manually verifies delivery
    @Transactional
    public DispatchResponse confirmDelivery(
            String email,
            Long dispatchId,
            DeliveryConfirmationRequest request) {

        User coordinator = volunteerService.requireRole(
                email, Role.COORDINATOR);

        DispatchTask task = findTaskForUpdate(dispatchId);

        checkAccess(coordinator, task);

        if (task.getStatus() != DispatchStatus.DELIVERED) {

            throw new BusinessException(
                "Task must be delivered before verification"
            );
        }

        if (proofRepository.existsByDispatchId(
                dispatchId)) {

            throw new BusinessException(
                "Delivery has already been verified"
            );
        }

        BigDecimal received = request.receivedQuantity();

        if (received == null
                || received.signum() < 0
                || task.getDeliveredQuantity() == null
                || received.compareTo(
                    task.getDeliveredQuantity()) > 0) {

            throw new BusinessException(
                "Received quantity is invalid",
                HttpStatus.UNPROCESSABLE_ENTITY
            );
        }

        DeliveryProof proof = new DeliveryProof();

        proof.setDispatch(task);
        proof.setConfirmedBy(coordinator);

        proof.setReceivedQuantity(received);

        proof.setAcknowledgementNotes(
            request.acknowledgementNotes()
        );

        proof.setConfirmedAt(LocalDateTime.now());

        proofRepository.save(proof);

        task.setStatus(DispatchStatus.VERIFIED);

        dispatchRepository.save(task);

        saveHistory(
            task,
            coordinator,
            DispatchStatus.DELIVERED,
            DispatchStatus.VERIFIED,
            "Received quantity: " + received
                + ". " + request.acknowledgementNotes()
        );

        return toResponse(task);
    }


    // 8. View task status history
    public List<HistoryResponse> getHistory(
            String email,
            Long dispatchId) {

        User user = volunteerService.getActiveUser(email);

        DispatchTask task = findTask(dispatchId);

        checkAccess(user, task);

        return historyRepository
                .findByDispatchIdOrderByUpdatedAtAsc(
                    dispatchId
                )
                .stream()
                .map(history -> new HistoryResponse(

                    history.getId(),

                    history.getDispatch().getId(),

                    history.getPreviousStatus(),

                    history.getNewStatus(),

                    history.getUpdatedBy().getId(),

                    history.getUpdatedBy().getName(),

                    history.getRemarks(),

                    history.getUpdatedAt()

                ))
                .toList();
    }


    // 9. Find task by ID
    private DispatchTask findTask(Long id) {

        return dispatchRepository.findById(id)
                .orElseThrow(() ->
                    new ResourceNotFoundException(
                        "Dispatch task not found with ID: "
                            + id
                    )
                );
    }


    // 10. Find and lock task during update
    private DispatchTask findTaskForUpdate(Long id) {

        return dispatchRepository.findByIdForUpdate(id)
                .orElseThrow(() ->
                    new ResourceNotFoundException(
                        "Dispatch task not found with ID: "
                            + id
                    )
                );
    }


    // 11. Check task ownership
    private void checkAccess(
            User user,
            DispatchTask task) {

        boolean allowed = false;

        if (user.getRole() == Role.VOLUNTEER) {

            allowed = task.getVolunteer()
                    .getId().equals(user.getId());

        } else if (user.getRole() == Role.COORDINATOR) {

            allowed = task.getAssignedBy()
                    .getId().equals(user.getId());
        }

        if (!allowed) {

            throw new BusinessException(
                "You do not have access to this task",
                HttpStatus.FORBIDDEN
            );
        }
    }


    // 12. Validate manual status transitions
    private void validateTransition(
            DispatchStatus current,
            DispatchStatus next) {

        boolean valid = switch (current) {

            case ASSIGNED ->
                next == DispatchStatus.ACCEPTED
                || next == DispatchStatus.DECLINED;

            case ACCEPTED ->
                next == DispatchStatus.PICKED_UP;

            case PICKED_UP ->
                next == DispatchStatus.IN_TRANSIT;

            case IN_TRANSIT ->
                next == DispatchStatus.DELIVERED;

            default -> false;
        };

        if (!valid) {

            throw new BusinessException(
                "Invalid status transition from "
                    + current + " to " + next
            );
        }
    }


    // 13. Validate resource quantity
    private void validateQuantity(
            BigDecimal quantity,
            BigDecimal maximum) {

        if (quantity == null
                || quantity.signum() <= 0) {

            throw new BusinessException(
                "Quantity must be greater than zero",
                HttpStatus.UNPROCESSABLE_ENTITY
            );
        }

        if (maximum == null
                || quantity.compareTo(maximum) > 0) {

            throw new BusinessException(
                "Quantity exceeds allowed quantity",
                HttpStatus.UNPROCESSABLE_ENTITY
            );
        }
    }


    // 14. Record status change history
    private void saveHistory(
            DispatchTask task,
            User actor,
            DispatchStatus previous,
            DispatchStatus next,
            String remarks) {

        DispatchStatusHistory history =
                new DispatchStatusHistory();

        history.setDispatch(task);
        history.setUpdatedBy(actor);

        history.setPreviousStatus(previous);
        history.setNewStatus(next);

        history.setRemarks(remarks);
        history.setUpdatedAt(LocalDateTime.now());

        historyRepository.save(history);
    }


    // 15. Convert entity into response DTO
    private DispatchResponse toResponse(
            DispatchTask task) {

        return new DispatchResponse(

            task.getId(),

            task.getAllocation().getId(),

            task.getVolunteer().getId(),

            task.getVolunteer().getName(),

            task.getAssignedBy().getId(),

            task.getAssignedBy().getName(),

            task.getAllocation().getResourceName(),

            task.getAllocation().getAllocatedQuantity(),

            task.getAllocation().getUnit(),

            task.getPickupLocation(),

            task.getDeliveryLocation(),

            task.getPlannedAt(),

            task.getAssignedAt(),

            task.getAcceptedAt(),

            task.getPickedUpAt(),

            task.getDeliveredAt(),

            task.getPickupQuantity(),

            task.getDeliveredQuantity(),

            task.getStatus(),

            task.getRemarks()
        );
    }
}