package com.relieflink.services;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import com.relieflink.dto.AuditEventDTO;
import com.relieflink.dto.DispatchCancellationRequest;
import com.relieflink.dto.DispatchDetailsDTO;
import com.relieflink.dto.DispatchReassignmentRequest;
import com.relieflink.dto.DispatchReplanRequest;
import com.relieflink.dto.DispatchRequest;
import com.relieflink.dto.DispatchRescheduleRequest;
import com.relieflink.dto.DispatchResponse;
import com.relieflink.dto.EligibleAllocationDTO;
import com.relieflink.dto.PagedResponse;
import com.relieflink.exceptions.BadRequestException;
import com.relieflink.exceptions.ConflictException;
import com.relieflink.exceptions.ResourceNotFoundException;
import com.relieflink.models.AidNeed;
import com.relieflink.models.Allocation;
import com.relieflink.models.AllocationStatus;
import com.relieflink.models.CoordinatorAreaSupport;
import com.relieflink.models.DispatchStatus;
import com.relieflink.models.DispatchTask;
import com.relieflink.models.NeedStatus;
import com.relieflink.models.NotificationSeverity;
import com.relieflink.models.NotificationType;
import com.relieflink.models.OfferStatus;
import com.relieflink.models.PartnerOrganization;
import com.relieflink.models.ResourceOffer;
import com.relieflink.models.Role;
import com.relieflink.models.UrgencyLevel;
import com.relieflink.models.User;
import com.relieflink.models.VerificationStatus;
import com.relieflink.repos.AidNeedRepo;
import com.relieflink.repos.AllocationRepo;
import com.relieflink.repos.DispatchTaskRepo;
import com.relieflink.repos.ResourceOfferRepo;
import com.relieflink.repos.UserRepo;

import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Predicate;

@Service
public class DispatchServiceImpl implements DispatchService {

	private static final int MAX_PAGE_SIZE = 50;
	private static final Set<String> ALLOWED_DISPATCH_SORTS = Set.of(
		"createdAt",
		"assignedAt",
		"plannedPickupAt",
		"plannedDeliveryAt",
		"status"
	);

	@Autowired
	private DispatchTaskRepo dispatchTaskRepo;

	@Autowired
	private AllocationRepo allocationRepo;

	@Autowired
	private AidNeedRepo aidNeedRepo;

	@Autowired
	private ResourceOfferRepo resourceOfferRepo;

	@Autowired
	private UserRepo userRepo;

	@Autowired
	private AuditService auditService;

	@Autowired
	private NotificationService notificationService;

	@Autowired
	private NotificationRecipientService recipientService;

	@Autowired
	private TrackingSessionService trackingSessionService;

	@Override
	@Transactional(readOnly = true)
	public PagedResponse<EligibleAllocationDTO> getEligibleAllocationsForDispatch(
			String coordinatorEmail,
			String search,
			String category,
			UrgencyLevel urgency,
			String area,
			int page,
			int size,
			String sort) {
		User coordinator = loadCoordinator(coordinatorEmail);
		validatePagination(page, size, null, null);
		List<String> assignedAreaKeys = CoordinatorAreaSupport.normalizedAreaKeys(coordinator);
		if (assignedAreaKeys.isEmpty()) {
			return new PagedResponse<>(List.of(), page, size, 0L, 0, true, true);
		}
		Sort sortOrder = parseAllocationSort(sort);
		Pageable pageable = PageRequest.of(page, size, sortOrder);

		String normalizedCategory = (category != null && !category.isBlank())
			? NeedValidationSupport.validateCategory(category)
			: null;

		LocalDateTime now = LocalDateTime.now();
		Specification<Allocation> spec = buildEligibleAllocationSpecification(
			assignedAreaKeys,
			search,
			normalizedCategory,
			urgency,
			area,
			now
		);

		Page<Allocation> resultPage = allocationRepo.findAll(spec, pageable);
		List<EligibleAllocationDTO> content = resultPage.getContent().stream()
			.map(this::toEligibleAllocationDTO)
			.toList();

		return new PagedResponse<>(
			content,
			resultPage.getNumber(),
			resultPage.getSize(),
			resultPage.getTotalElements(),
			resultPage.getTotalPages(),
			resultPage.isFirst(),
			resultPage.isLast()
		);
	}

	@Override
	@Transactional(isolation = Isolation.READ_COMMITTED)
	public DispatchDetailsDTO createDispatch(String coordinatorEmail, DispatchRequest request) {
		User coordinator = loadCoordinator(coordinatorEmail);
		if (request == null) {
			throw new BadRequestException("Dispatch request payload is required.");
		}
		if (request.getAllocationId() == null) {
			throw new BadRequestException("Allocation ID is required.");
		}
		if (request.getVolunteerId() == null) {
			throw new BadRequestException("Volunteer ID is required.");
		}

		Allocation allocationRef = allocationRepo.findDetailsById(request.getAllocationId())
			.orElseThrow(() -> new ResourceNotFoundException(
				"Allocation not found with id: " + request.getAllocationId()
			));

		// Deterministic lock order matching Module 6: AidNeed -> ResourceOffer -> Allocation -> Volunteer User
		AidNeed need = aidNeedRepo.findByIdForUpdate(allocationRef.getNeed().getId())
			.orElseThrow(() -> new ResourceNotFoundException("Community need not found."));
		CoordinatorAreaSupport.requireAreaAccess(coordinator, need.getArea(), "create dispatch tasks in this area");
		resourceOfferRepo.findByIdForUpdate(allocationRef.getOffer().getId())
			.orElseThrow(() -> new ResourceNotFoundException("Resource offer not found."));
		Allocation allocation = allocationRepo.findByIdForUpdate(request.getAllocationId())
			.orElseThrow(() -> new ResourceNotFoundException(
				"Allocation not found with id: " + request.getAllocationId()
			));

		User volunteer = lockAndValidateVolunteer(request.getVolunteerId());

		LocalDateTime now = LocalDateTime.now();
		DispatchTask existingTask = dispatchTaskRepo.findByAllocationId(allocation.getId()).orElse(null);
		if (existingTask != null && existingTask.getStatus() != DispatchStatus.CANCELLED) {
			throw new ConflictException(
				"Allocation #" + allocation.getId() + " already has an active dispatch task (#"
				+ existingTask.getId() + ", status " + existingTask.getStatus().name() + ")."
			);
		}

		DispatchSupport.validateAllocationForDispatchOrReplan(allocation, false, now);
		DispatchSupport.validateSchedule(
			request.getPlannedPickupAt(),
			request.getPlannedDeliveryAt(),
			allocation.getOffer(),
			allocation.getNeed(),
			now
		);

		Long excludeId = existingTask != null ? existingTask.getId() : null;
		validateNoOverlappingVolunteerSchedule(
			volunteer,
			excludeId,
			request.getPlannedPickupAt(),
			request.getPlannedDeliveryAt()
		);

		String remarks = normalizeOptionalText(request.getRemarks());

		DispatchTask task = existingTask != null ? existingTask : new DispatchTask();
		boolean replannedFromCancelled = existingTask != null;
		task.setAllocation(allocation);
		task.setVolunteer(volunteer);
		task.setAssignedBy(coordinator);
		task.setAssignedAt(now);
		task.setPlannedPickupAt(request.getPlannedPickupAt());
		task.setPlannedDeliveryAt(request.getPlannedDeliveryAt());
		task.setPlannedAt(request.getPlannedDeliveryAt());
		task.setAcceptedAt(null);
		task.setDeclinedAt(null);
		task.setDeclineReason(null);
		task.setCancelledBy(null);
		task.setCancelledAt(null);
		task.setCancellationReason(null);
		task.setRemarks(remarks);
		task.setStatus(DispatchStatus.ASSIGNED);

		DispatchTask savedTask = dispatchTaskRepo.saveAndFlush(task);

		allocation.setStatus(AllocationStatus.DISPATCHED);
		allocationRepo.saveAndFlush(allocation);

		if (replannedFromCancelled) {
			auditService.recordEvent(
				coordinator,
				DispatchSupport.ENTITY_TYPE_DISPATCH,
				savedTask.getId(),
				"DISPATCH_REPLANNED",
				"Replanned previously cancelled Dispatch #" + savedTask.getId() + " for Allocation #"
					+ allocation.getId() + " (Pickup " + savedTask.getPlannedPickupAt()
					+ ", Delivery " + savedTask.getPlannedDeliveryAt() + ")."
			);
		} else {
			auditService.recordEvent(
				coordinator,
				DispatchSupport.ENTITY_TYPE_DISPATCH,
				savedTask.getId(),
				"DISPATCH_CREATED",
				"Created Dispatch #" + savedTask.getId() + " for Allocation #" + allocation.getId()
					+ " (" + allocation.getAllocatedQty() + " " + allocation.getNeed().getUnit() + " "
					+ allocation.getOffer().getResourceName() + ", Pickup " + savedTask.getPlannedPickupAt()
					+ ", Delivery " + savedTask.getPlannedDeliveryAt() + ")."
			);
		}
		auditService.recordEvent(
			coordinator,
			DispatchSupport.ENTITY_TYPE_DISPATCH,
			savedTask.getId(),
			"VOLUNTEER_ASSIGNED",
			"Assigned Volunteer #" + volunteer.getId() + " (" + volunteer.getName() + ") to Dispatch #"
				+ savedTask.getId() + "."
		);
		long eventStamp = System.nanoTime();
		notificationService.notifyUser(
			volunteer,
			NotificationType.TASK_ASSIGNED,
			NotificationSeverity.INFO,
			"New dispatch task assigned",
			"You have been assigned Dispatch #" + savedTask.getId() + " (" + allocation.getNeed().getCategory()
				+ ", pickup " + savedTask.getPlannedPickupAt() + ").",
			DispatchSupport.ENTITY_TYPE_DISPATCH,
			savedTask.getId(),
			"TASK_ASSIGNED:" + savedTask.getId() + ":v" + volunteer.getId() + ":" + eventStamp
		);
		recipientService.resolvePartnerOwner(allocation.getOffer()).ifPresent(owner ->
			notificationService.notifyUser(
				owner,
				NotificationType.TASK_ASSIGNED,
				NotificationSeverity.INFO,
				"Resource pickup scheduled",
				"Volunteer dispatch #" + savedTask.getId() + " was scheduled for pickup at "
					+ savedTask.getPlannedPickupAt() + " for offer '" + allocation.getOffer().getResourceName() + "'.",
				DispatchSupport.ENTITY_TYPE_DISPATCH,
				savedTask.getId(),
				"TASK_ASSIGNED:partner:" + savedTask.getId() + ":" + eventStamp
			)
		);

		DispatchTask refreshed = dispatchTaskRepo.findDetailsById(savedTask.getId()).orElse(savedTask);
		List<AuditEventDTO> history = auditService.getEntityHistory(DispatchSupport.ENTITY_TYPE_DISPATCH, savedTask.getId());
		return DispatchSupport.toDetailsDTO(refreshed, history, false, LocalDateTime.now());
	}

	@Override
	@Transactional(readOnly = true)
	public PagedResponse<DispatchResponse> getCoordinatorDispatches(
			String coordinatorEmail,
			String search,
			Long volunteerId,
			Long partnerId,
			String category,
			String area,
			DispatchStatus status,
			LocalDateTime from,
			LocalDateTime to,
			Boolean overdue,
			int page,
			int size,
			String sort) {
		User coordinator = loadCoordinator(coordinatorEmail);
		validatePagination(page, size, from, to);
		List<String> assignedAreaKeys = CoordinatorAreaSupport.normalizedAreaKeys(coordinator);
		if (assignedAreaKeys.isEmpty()) {
			return new PagedResponse<>(List.of(), page, size, 0L, 0, true, true);
		}
		Sort sortOrder = parseDispatchSort(sort);
		Pageable pageable = PageRequest.of(page, size, sortOrder);

		String normalizedCategory = (category != null && !category.isBlank())
			? NeedValidationSupport.validateCategory(category)
			: null;

		LocalDateTime now = LocalDateTime.now();
		Specification<DispatchTask> spec = buildDispatchSpecification(
			assignedAreaKeys,
			search,
			volunteerId,
			partnerId,
			normalizedCategory,
			area,
			status,
			from,
			to,
			overdue,
			now
		);

		Page<DispatchTask> resultPage = dispatchTaskRepo.findAll(spec, pageable);
		List<DispatchResponse> content = resultPage.getContent().stream()
			.map(task -> DispatchSupport.toResponse(task, now))
			.toList();

		return new PagedResponse<>(
			content,
			resultPage.getNumber(),
			resultPage.getSize(),
			resultPage.getTotalElements(),
			resultPage.getTotalPages(),
			resultPage.isFirst(),
			resultPage.isLast()
		);
	}

	@Override
	@Transactional(readOnly = true)
	public DispatchDetailsDTO getCoordinatorDispatchById(String coordinatorEmail, Long id) {
		User coordinator = loadCoordinator(coordinatorEmail);
		DispatchTask task = dispatchTaskRepo.findDetailsById(id)
			.orElseThrow(() -> new ResourceNotFoundException("Dispatch task not found with id: " + id));
		CoordinatorAreaSupport.requireAreaAccess(
			coordinator,
			task.getAllocation().getNeed().getArea(),
			"view dispatch task details"
		);
		List<AuditEventDTO> history = auditService.getEntityHistory(DispatchSupport.ENTITY_TYPE_DISPATCH, id);
		return DispatchSupport.toDetailsDTO(task, history, false, LocalDateTime.now());
	}

	@Override
	@Transactional(isolation = Isolation.READ_COMMITTED)
	public DispatchDetailsDTO reassignVolunteer(
			Long id,
			String coordinatorEmail,
			DispatchReassignmentRequest request) {
		User coordinator = loadCoordinator(coordinatorEmail);
		if (request == null || request.getVolunteerId() == null) {
			throw new BadRequestException("Target volunteer ID is required.");
		}
		if (request.getReason() == null || request.getReason().isBlank()) {
			throw new BadRequestException("Reassignment reason is required.");
		}
		if ((request.getPlannedPickupAt() != null && request.getPlannedDeliveryAt() == null)
				|| (request.getPlannedPickupAt() == null && request.getPlannedDeliveryAt() != null)) {
			throw new BadRequestException("Both plannedPickupAt and plannedDeliveryAt are required when updating schedule.");
		}
		String reason = request.getReason().trim();

		DispatchTask taskRef = dispatchTaskRepo.findDetailsById(id)
			.orElseThrow(() -> new ResourceNotFoundException("Dispatch task not found with id: " + id));

		Allocation allocation = lockAllocationAndParents(taskRef.getAllocation().getId());
		CoordinatorAreaSupport.requireAreaAccess(
			coordinator,
			allocation.getNeed().getArea(),
			"reassign dispatch tasks"
		);
		DispatchTask task = dispatchTaskRepo.findByIdForUpdate(id)
			.orElseThrow(() -> new ResourceNotFoundException("Dispatch task not found with id: " + id));

		if (!DispatchSupport.MODIFIABLE_BEFORE_PICKUP_STATUSES.contains(task.getStatus())
				|| task.getPickedUpAt() != null) {
			throw new ConflictException(
				"Dispatch task #" + id + " cannot be reassigned in status " + task.getStatus().name() + "."
			);
		}

		LocalDateTime now = LocalDateTime.now();
		DispatchSupport.validateAllocationForDispatchOrReplan(allocation, true, now);

		User previousVolunteer = task.getVolunteer();
		Long prevId = previousVolunteer != null ? previousVolunteer.getId() : null;
		User newVolunteer = lockVolunteersAndReturnTarget(prevId, request.getVolunteerId());

		LocalDateTime targetPickup = request.getPlannedPickupAt() != null
			? request.getPlannedPickupAt()
			: task.getPlannedPickupAt();
		LocalDateTime targetDelivery = request.getPlannedDeliveryAt() != null
			? request.getPlannedDeliveryAt()
			: DispatchSupport.effectiveDeliveryDeadline(task);

		if (request.getPlannedPickupAt() != null) {
			DispatchSupport.validateSchedule(
				targetPickup,
				targetDelivery,
				allocation.getOffer(),
				allocation.getNeed(),
				now
			);
		}

		validateNoOverlappingVolunteerSchedule(newVolunteer, task.getId(), targetPickup, targetDelivery);

		String prevVolunteerLabel = previousVolunteer != null
			? "#" + previousVolunteer.getId() + " (" + previousVolunteer.getName() + ")"
			: "unassigned";

		task.setVolunteer(newVolunteer);
		task.setAssignedBy(coordinator);
		task.setAssignedAt(now);
		task.setAcceptedAt(null);
		task.setDeclinedAt(null);
		task.setDeclineReason(null);
		task.setPlannedPickupAt(targetPickup);
		task.setPlannedDeliveryAt(targetDelivery);
		task.setPlannedAt(targetDelivery);
		task.setStatus(DispatchStatus.ASSIGNED);

		DispatchTask saved = dispatchTaskRepo.saveAndFlush(task);
		trackingSessionService.closeSessionForReassignment(saved, coordinator, previousVolunteer, reason, now);

		auditService.recordEvent(
			coordinator,
			DispatchSupport.ENTITY_TYPE_DISPATCH,
			saved.getId(),
			"VOLUNTEER_REASSIGNED",
			"Reassigned Dispatch #" + saved.getId() + " from Volunteer " + prevVolunteerLabel
				+ " to Volunteer #" + newVolunteer.getId() + " (" + newVolunteer.getName()
				+ "). Reason: " + reason
		);
		long eventStamp = System.nanoTime();
		if (previousVolunteer != null && !Objects.equals(previousVolunteer.getId(), newVolunteer.getId())) {
			notificationService.notifyUser(
				previousVolunteer,
				NotificationType.TASK_REASSIGNED,
				NotificationSeverity.INFO,
				"Dispatch task reassigned",
				"Dispatch #" + saved.getId() + " has been reassigned to another volunteer. Reason: " + reason,
				DispatchSupport.ENTITY_TYPE_DISPATCH,
				saved.getId(),
				"TASK_REASSIGNED:prev:" + saved.getId() + ":v" + previousVolunteer.getId() + ":" + eventStamp
			);
		}
		notificationService.notifyUser(
			newVolunteer,
			NotificationType.TASK_ASSIGNED,
			NotificationSeverity.INFO,
			"New dispatch task assigned",
			"You have been assigned Dispatch #" + saved.getId() + " (" + allocation.getNeed().getCategory()
				+ ", pickup " + saved.getPlannedPickupAt() + ").",
			DispatchSupport.ENTITY_TYPE_DISPATCH,
			saved.getId(),
			"TASK_ASSIGNED:" + saved.getId() + ":v" + newVolunteer.getId() + ":" + eventStamp
		);

		DispatchTask refreshed = dispatchTaskRepo.findDetailsById(saved.getId()).orElse(saved);
		List<AuditEventDTO> history = auditService.getEntityHistory(DispatchSupport.ENTITY_TYPE_DISPATCH, saved.getId());
		return DispatchSupport.toDetailsDTO(refreshed, history, false, LocalDateTime.now());
	}

	@Override
	@Transactional(isolation = Isolation.READ_COMMITTED)
	public DispatchDetailsDTO rescheduleDispatch(
			Long id,
			String coordinatorEmail,
			DispatchRescheduleRequest request) {
		User coordinator = loadCoordinator(coordinatorEmail);
		if (request == null) {
			throw new BadRequestException("Reschedule request payload is required.");
		}
		if (request.getReason() == null || request.getReason().isBlank()) {
			throw new BadRequestException("Rescheduling reason is required.");
		}
		String reason = request.getReason().trim();

		DispatchTask taskRef = dispatchTaskRepo.findDetailsById(id)
			.orElseThrow(() -> new ResourceNotFoundException("Dispatch task not found with id: " + id));

		Allocation allocation = lockAllocationAndParents(taskRef.getAllocation().getId());
		CoordinatorAreaSupport.requireAreaAccess(
			coordinator,
			allocation.getNeed().getArea(),
			"reschedule dispatch tasks"
		);
		DispatchTask task = dispatchTaskRepo.findByIdForUpdate(id)
			.orElseThrow(() -> new ResourceNotFoundException("Dispatch task not found with id: " + id));

		if (!DispatchSupport.MODIFIABLE_BEFORE_PICKUP_STATUSES.contains(task.getStatus())
				|| task.getPickedUpAt() != null) {
			throw new ConflictException(
				"Dispatch task #" + id + " cannot be rescheduled in status " + task.getStatus().name() + "."
			);
		}

		LocalDateTime now = LocalDateTime.now();
		DispatchSupport.validateAllocationForDispatchOrReplan(allocation, true, now);
		DispatchSupport.validateSchedule(
			request.getPlannedPickupAt(),
			request.getPlannedDeliveryAt(),
			allocation.getOffer(),
			allocation.getNeed(),
			now
		);

		User assignedVolunteer = task.getVolunteer() != null
			? lockAndValidateVolunteer(task.getVolunteer().getId())
			: null;
		if (assignedVolunteer != null) {
			validateNoOverlappingVolunteerSchedule(
				assignedVolunteer,
				task.getId(),
				request.getPlannedPickupAt(),
				request.getPlannedDeliveryAt()
			);
		}

		LocalDateTime prevPickup = task.getPlannedPickupAt();
		LocalDateTime prevDelivery = DispatchSupport.effectiveDeliveryDeadline(task);
		boolean scheduleChanged = !Objects.equals(prevPickup, request.getPlannedPickupAt())
			|| !Objects.equals(prevDelivery, request.getPlannedDeliveryAt());

		task.setPlannedPickupAt(request.getPlannedPickupAt());
		task.setPlannedDeliveryAt(request.getPlannedDeliveryAt());
		task.setPlannedAt(request.getPlannedDeliveryAt());

		boolean resetAcceptance = false;
		if (task.getStatus() == DispatchStatus.ACCEPTED && scheduleChanged) {
			task.setAcceptedAt(null);
			task.setAssignedBy(coordinator);
			task.setAssignedAt(now);
			task.setStatus(DispatchStatus.ASSIGNED);
			resetAcceptance = true;
		} else if (task.getStatus() == DispatchStatus.DECLINED) {
			task.setDeclinedAt(null);
			task.setDeclineReason(null);
			task.setAssignedBy(coordinator);
			task.setAssignedAt(now);
			task.setStatus(DispatchStatus.ASSIGNED);
			resetAcceptance = true;
		}

		DispatchTask saved = dispatchTaskRepo.saveAndFlush(task);
		if (resetAcceptance) {
			trackingSessionService.cancelSession(
				saved,
				coordinator,
				"Rescheduled pending volunteer reconfirmation: " + reason,
				now
			);
		}

		String resetNote = resetAcceptance ? " Acceptance reset to ASSIGNED pending volunteer reconfirmation." : "";
		auditService.recordEvent(
			coordinator,
			DispatchSupport.ENTITY_TYPE_DISPATCH,
			saved.getId(),
			"DISPATCH_RESCHEDULED",
			"Rescheduled Dispatch #" + saved.getId() + " from [" + prevPickup + " .. " + prevDelivery
				+ "] to [" + saved.getPlannedPickupAt() + " .. " + saved.getPlannedDeliveryAt()
				+ "]. Reason: " + reason + resetNote
		);
		if (saved.getVolunteer() != null) {
			long eventStamp = System.nanoTime();
			notificationService.notifyUser(
				saved.getVolunteer(),
				NotificationType.TASK_ASSIGNED,
				NotificationSeverity.INFO,
				"Dispatch task schedule updated",
				"Dispatch #" + saved.getId() + " was rescheduled to pickup " + saved.getPlannedPickupAt()
					+ " and delivery " + saved.getPlannedDeliveryAt() + ".",
				DispatchSupport.ENTITY_TYPE_DISPATCH,
				saved.getId(),
				"TASK_RESCHEDULED:" + saved.getId() + ":v" + saved.getVolunteer().getId() + ":" + eventStamp
			);
		}

		DispatchTask refreshed = dispatchTaskRepo.findDetailsById(saved.getId()).orElse(saved);
		List<AuditEventDTO> history = auditService.getEntityHistory(DispatchSupport.ENTITY_TYPE_DISPATCH, saved.getId());
		return DispatchSupport.toDetailsDTO(refreshed, history, false, LocalDateTime.now());
	}

	@Override
	@Transactional(isolation = Isolation.READ_COMMITTED)
	public DispatchDetailsDTO cancelDispatch(
			Long id,
			String coordinatorEmail,
			DispatchCancellationRequest request) {
		User coordinator = loadCoordinator(coordinatorEmail);
		if (request == null || request.getReason() == null || request.getReason().isBlank()) {
			throw new BadRequestException("Cancellation reason is required.");
		}
		String reason = request.getReason().trim();

		DispatchTask taskRef = dispatchTaskRepo.findDetailsById(id)
			.orElseThrow(() -> new ResourceNotFoundException("Dispatch task not found with id: " + id));

		Allocation allocation = lockAllocationAndParents(taskRef.getAllocation().getId());
		CoordinatorAreaSupport.requireAreaAccess(
			coordinator,
			allocation.getNeed().getArea(),
			"cancel dispatch tasks"
		);
		DispatchTask task = dispatchTaskRepo.findByIdForUpdate(id)
			.orElseThrow(() -> new ResourceNotFoundException("Dispatch task not found with id: " + id));

		if (task.getStatus() == DispatchStatus.CANCELLED) {
			throw new ConflictException("Dispatch task #" + id + " is already cancelled.");
		}
		if (!DispatchSupport.MODIFIABLE_BEFORE_PICKUP_STATUSES.contains(task.getStatus())
				|| task.getPickedUpAt() != null
				|| task.getDeliveredAt() != null) {
			throw new ConflictException(
				"Dispatch task #" + id + " cannot be cancelled in status " + task.getStatus().name() + "."
			);
		}

		LocalDateTime now = LocalDateTime.now();
		task.setStatus(DispatchStatus.CANCELLED);
		task.setCancelledBy(coordinator);
		task.setCancelledAt(now);
		task.setCancellationReason(reason);
		DispatchTask saved = dispatchTaskRepo.saveAndFlush(task);
		trackingSessionService.cancelSession(saved, coordinator, reason, now);

		if (allocation.getStatus() == AllocationStatus.DISPATCHED) {
			allocation.setStatus(AllocationStatus.RESERVED);
			allocationRepo.saveAndFlush(allocation);
		}

		auditService.recordEvent(
			coordinator,
			DispatchSupport.ENTITY_TYPE_DISPATCH,
			saved.getId(),
			"DISPATCH_CANCELLED",
			"Cancelled Dispatch #" + saved.getId() + " and returned Allocation #" + allocation.getId()
				+ " to " + allocation.getStatus().name() + " (reservation intact). Reason: " + reason
		);
		long eventStamp = System.nanoTime();
		if (saved.getVolunteer() != null) {
			notificationService.notifyUser(
				saved.getVolunteer(),
				NotificationType.TASK_CANCELLED,
				NotificationSeverity.WARNING,
				"Dispatch task cancelled",
				"Dispatch #" + saved.getId() + " was cancelled. Reason: " + reason,
				DispatchSupport.ENTITY_TYPE_DISPATCH,
				saved.getId(),
				"TASK_CANCELLED:" + saved.getId() + ":v" + saved.getVolunteer().getId() + ":" + eventStamp
			);
		}
		recipientService.resolvePartnerOwner(allocation.getOffer()).ifPresent(owner ->
			notificationService.notifyUser(
				owner,
				NotificationType.TASK_CANCELLED,
				NotificationSeverity.INFO,
				"Scheduled dispatch cancelled",
				"Dispatch #" + saved.getId() + " for offer '" + allocation.getOffer().getResourceName()
					+ "' was cancelled. Reason: " + reason,
				DispatchSupport.ENTITY_TYPE_DISPATCH,
				saved.getId(),
				"TASK_CANCELLED:partner:" + saved.getId() + ":" + eventStamp
			)
		);

		DispatchTask refreshed = dispatchTaskRepo.findDetailsById(saved.getId()).orElse(saved);
		List<AuditEventDTO> history = auditService.getEntityHistory(DispatchSupport.ENTITY_TYPE_DISPATCH, saved.getId());
		return DispatchSupport.toDetailsDTO(refreshed, history, false, LocalDateTime.now());
	}

	@Override
	@Transactional(isolation = Isolation.READ_COMMITTED)
	public DispatchDetailsDTO replanDispatch(
			Long id,
			String coordinatorEmail,
			DispatchReplanRequest request) {
		User coordinator = loadCoordinator(coordinatorEmail);
		if (request == null) {
			throw new BadRequestException("Replan request payload is required.");
		}
		if (request.getVolunteerId() == null) {
			throw new BadRequestException("Volunteer ID is required.");
		}
		if (request.getReason() == null || request.getReason().isBlank()) {
			throw new BadRequestException("Replan reason is required.");
		}
		String reason = request.getReason().trim();

		DispatchTask taskRef = dispatchTaskRepo.findDetailsById(id)
			.orElseThrow(() -> new ResourceNotFoundException("Dispatch task not found with id: " + id));

		Allocation allocation = lockAllocationAndParents(taskRef.getAllocation().getId());
		CoordinatorAreaSupport.requireAreaAccess(
			coordinator,
			allocation.getNeed().getArea(),
			"replan dispatch tasks"
		);
		DispatchTask task = dispatchTaskRepo.findByIdForUpdate(id)
			.orElseThrow(() -> new ResourceNotFoundException("Dispatch task not found with id: " + id));
		User volunteer = lockAndValidateVolunteer(request.getVolunteerId());

		if (task.getStatus() != DispatchStatus.CANCELLED) {
			throw new ConflictException(
				"Only CANCELLED dispatch tasks can be replanned. Current status: " + task.getStatus().name() + "."
			);
		}
		if (task.getPickedUpAt() != null || task.getDeliveredAt() != null || task.getDeliveryProof() != null) {
			throw new ConflictException("Tasks with physical handover or delivery proof cannot be replanned.");
		}

		LocalDateTime now = LocalDateTime.now();
		DispatchSupport.validateAllocationForDispatchOrReplan(allocation, false, now);
		DispatchSupport.validateSchedule(
			request.getPlannedPickupAt(),
			request.getPlannedDeliveryAt(),
			allocation.getOffer(),
			allocation.getNeed(),
			now
		);
		validateNoOverlappingVolunteerSchedule(
			volunteer,
			task.getId(),
			request.getPlannedPickupAt(),
			request.getPlannedDeliveryAt()
		);

		task.setVolunteer(volunteer);
		task.setAssignedBy(coordinator);
		task.setAssignedAt(now);
		task.setPlannedPickupAt(request.getPlannedPickupAt());
		task.setPlannedDeliveryAt(request.getPlannedDeliveryAt());
		task.setPlannedAt(request.getPlannedDeliveryAt());
		task.setAcceptedAt(null);
		task.setDeclinedAt(null);
		task.setDeclineReason(null);
		task.setCancelledBy(null);
		task.setCancelledAt(null);
		task.setCancellationReason(null);
		if (request.getRemarks() != null) {
			task.setRemarks(normalizeOptionalText(request.getRemarks()));
		}
		task.setStatus(DispatchStatus.ASSIGNED);

		DispatchTask saved = dispatchTaskRepo.saveAndFlush(task);

		allocation.setStatus(AllocationStatus.DISPATCHED);
		allocationRepo.saveAndFlush(allocation);

		auditService.recordEvent(
			coordinator,
			DispatchSupport.ENTITY_TYPE_DISPATCH,
			saved.getId(),
			"DISPATCH_REPLANNED",
			"Replanned Dispatch #" + saved.getId() + " for Allocation #" + allocation.getId()
				+ " (Pickup " + saved.getPlannedPickupAt() + ", Delivery " + saved.getPlannedDeliveryAt()
				+ "). Reason: " + reason
		);
		auditService.recordEvent(
			coordinator,
			DispatchSupport.ENTITY_TYPE_DISPATCH,
			saved.getId(),
			"VOLUNTEER_ASSIGNED",
			"Assigned Volunteer #" + volunteer.getId() + " (" + volunteer.getName() + ") to Dispatch #"
				+ saved.getId() + "."
		);
		long eventStamp = System.nanoTime();
		notificationService.notifyUser(
			volunteer,
			NotificationType.TASK_ASSIGNED,
			NotificationSeverity.INFO,
			"Dispatch task assigned (replanned)",
			"You have been assigned replanned Dispatch #" + saved.getId() + " (pickup "
				+ saved.getPlannedPickupAt() + ").",
			DispatchSupport.ENTITY_TYPE_DISPATCH,
			saved.getId(),
			"TASK_REPLANNED:" + saved.getId() + ":v" + volunteer.getId() + ":" + eventStamp
		);

		DispatchTask refreshed = dispatchTaskRepo.findDetailsById(saved.getId()).orElse(saved);
		List<AuditEventDTO> history = auditService.getEntityHistory(DispatchSupport.ENTITY_TYPE_DISPATCH, saved.getId());
		return DispatchSupport.toDetailsDTO(refreshed, history, false, LocalDateTime.now());
	}

	@Override
	public boolean isTaskOverdue(DispatchTask task, LocalDateTime referenceTime) {
		return DispatchSupport.isOverdue(task, referenceTime != null ? referenceTime : LocalDateTime.now());
	}

	private Allocation lockAllocationAndParents(Long allocationId) {
		Allocation ref = allocationRepo.findDetailsById(allocationId)
			.orElseThrow(() -> new ResourceNotFoundException("Allocation not found with id: " + allocationId));
		aidNeedRepo.findByIdForUpdate(ref.getNeed().getId())
			.orElseThrow(() -> new ResourceNotFoundException("Community need not found."));
		resourceOfferRepo.findByIdForUpdate(ref.getOffer().getId())
			.orElseThrow(() -> new ResourceNotFoundException("Resource offer not found."));
		return allocationRepo.findByIdForUpdate(allocationId)
			.orElseThrow(() -> new ResourceNotFoundException("Allocation not found with id: " + allocationId));
	}

	private User lockVolunteersAndReturnTarget(Long previousVolunteerId, Long targetVolunteerId) {
		if (previousVolunteerId != null && !previousVolunteerId.equals(targetVolunteerId)) {
			if (previousVolunteerId < targetVolunteerId) {
				userRepo.findByIdForUpdate(previousVolunteerId);
				return lockAndValidateVolunteer(targetVolunteerId);
			} else {
				User target = lockAndValidateVolunteer(targetVolunteerId);
				userRepo.findByIdForUpdate(previousVolunteerId);
				return target;
			}
		}
		return lockAndValidateVolunteer(targetVolunteerId);
	}

	private User lockAndValidateVolunteer(Long volunteerId) {
		User volunteer = userRepo.findByIdForUpdate(volunteerId)
			.orElseThrow(() -> new ResourceNotFoundException("Volunteer user not found with id: " + volunteerId));
		if (volunteer.getRole() != Role.VOLUNTEER) {
			throw new BadRequestException(
				"User #" + volunteerId + " does not have the VOLUNTEER role and cannot receive dispatch tasks."
			);
		}
		if (!volunteer.isActive()) {
			throw new ConflictException(
				"Volunteer user #" + volunteerId + " is deactivated and cannot receive dispatch tasks."
			);
		}
		return volunteer;
	}

	private void validateNoOverlappingVolunteerSchedule(
			User volunteer,
			Long excludeDispatchId,
			LocalDateTime plannedPickupAt,
			LocalDateTime plannedDeliveryAt) {
		List<DispatchTask> conflicts = dispatchTaskRepo.findOverlappingTasksForVolunteer(
			volunteer.getId(),
			DispatchSupport.ACTIVE_DISPATCH_STATUSES,
			excludeDispatchId,
			plannedPickupAt,
			plannedDeliveryAt
		);
		if (!conflicts.isEmpty()) {
			DispatchTask first = conflicts.get(0);
			throw new ConflictException(
				"Volunteer " + volunteer.getName() + " (#" + volunteer.getId()
				+ ") already has an overlapping dispatch task (#" + first.getId()
				+ " scheduled " + first.getPlannedPickupAt() + " to "
				+ DispatchSupport.effectiveDeliveryDeadline(first) + ")."
			);
		}
	}

	private Specification<Allocation> buildEligibleAllocationSpecification(
			List<String> assignedAreaKeys,
			String search,
			String category,
			UrgencyLevel urgency,
			String area,
			LocalDateTime now) {
		return (root, query, cb) -> {
			List<Predicate> predicates = new ArrayList<>();
			Join<Allocation, AidNeed> needJoin = root.join("need");
			Join<Allocation, ResourceOffer> offerJoin = root.join("offer");
			Join<ResourceOffer, PartnerOrganization> partnerJoin = offerJoin.join("partner");
			Join<Allocation, DispatchTask> dispatchJoin = root.join("dispatchTask", JoinType.LEFT);

			predicates.add(cb.lower(cb.trim(needJoin.get("area"))).in(assignedAreaKeys));

			predicates.add(cb.equal(root.get("status"), AllocationStatus.RESERVED));
			predicates.add(cb.greaterThan(root.get("allocatedQty"), BigDecimal.ZERO));
			predicates.add(cb.or(
				cb.isNull(dispatchJoin.get("id")),
				cb.equal(dispatchJoin.get("status"), DispatchStatus.CANCELLED)
			));

			predicates.add(cb.equal(partnerJoin.get("verificationStatus"), VerificationStatus.VERIFIED));
			predicates.add(cb.not(offerJoin.get("status").in(List.of(OfferStatus.WITHDRAWN, OfferStatus.EXPIRED))));
			predicates.add(cb.greaterThan(offerJoin.get("availableUntil"), now));
			predicates.add(needJoin.get("status").in(List.of(NeedStatus.OPEN, NeedStatus.PARTIALLY_FULFILLED)));
			predicates.add(cb.greaterThan(needJoin.get("validUntil"), now));

			if (search != null && !search.isBlank()) {
				String trimmed = search.trim();
				String pattern = "%" + trimmed.toLowerCase(Locale.ROOT) + "%";
				List<Predicate> searchOr = new ArrayList<>();
				searchOr.add(cb.like(cb.lower(offerJoin.get("resourceName")), pattern));
				searchOr.add(cb.like(cb.lower(partnerJoin.get("name")), pattern));
				searchOr.add(cb.like(cb.lower(needJoin.get("area")), pattern));
				searchOr.add(cb.like(cb.lower(offerJoin.get("area")), pattern));
				try {
					Long parsedId = Long.parseLong(trimmed);
					searchOr.add(cb.equal(root.get("id"), parsedId));
					searchOr.add(cb.equal(needJoin.get("id"), parsedId));
					searchOr.add(cb.equal(offerJoin.get("id"), parsedId));
				} catch (NumberFormatException ignored) {
				}
				predicates.add(cb.or(searchOr.toArray(new Predicate[0])));
			}

			if (category != null) {
				predicates.add(cb.equal(needJoin.get("category"), category));
			}
			if (urgency != null) {
				predicates.add(cb.equal(needJoin.get("urgency"), urgency));
			}
			if (area != null && !area.isBlank()) {
				String areaPattern = "%" + area.trim().toLowerCase(Locale.ROOT) + "%";
				predicates.add(cb.or(
					cb.like(cb.lower(needJoin.get("area")), areaPattern),
					cb.like(cb.lower(offerJoin.get("area")), areaPattern)
				));
			}

			return cb.and(predicates.toArray(new Predicate[0]));
		};
	}

	private Specification<DispatchTask> buildDispatchSpecification(
			List<String> assignedAreaKeys,
			String search,
			Long volunteerId,
			Long partnerId,
			String category,
			String area,
			DispatchStatus status,
			LocalDateTime from,
			LocalDateTime to,
			Boolean overdue,
			LocalDateTime now) {
		return (root, query, cb) -> {
			List<Predicate> predicates = new ArrayList<>();
			Join<DispatchTask, Allocation> allocJoin = root.join("allocation");
			Join<Allocation, AidNeed> needJoin = allocJoin.join("need");
			Join<Allocation, ResourceOffer> offerJoin = allocJoin.join("offer");
			Join<ResourceOffer, PartnerOrganization> partnerJoin = offerJoin.join("partner");
			Join<DispatchTask, User> volunteerJoin = root.join("volunteer", JoinType.LEFT);

			predicates.add(cb.lower(cb.trim(needJoin.get("area"))).in(assignedAreaKeys));

			if (search != null && !search.isBlank()) {
				String trimmed = search.trim();
				String pattern = "%" + trimmed.toLowerCase(Locale.ROOT) + "%";
				List<Predicate> searchOr = new ArrayList<>();
				searchOr.add(cb.like(cb.lower(offerJoin.get("resourceName")), pattern));
				searchOr.add(cb.like(cb.lower(volunteerJoin.get("name")), pattern));
				searchOr.add(cb.like(cb.lower(partnerJoin.get("name")), pattern));
				searchOr.add(cb.like(cb.lower(needJoin.get("area")), pattern));
				searchOr.add(cb.like(cb.lower(offerJoin.get("area")), pattern));
				try {
					Long parsedId = Long.parseLong(trimmed);
					searchOr.add(cb.equal(root.get("id"), parsedId));
					searchOr.add(cb.equal(allocJoin.get("id"), parsedId));
				} catch (NumberFormatException ignored) {
				}
				predicates.add(cb.or(searchOr.toArray(new Predicate[0])));
			}

			if (volunteerId != null) {
				predicates.add(cb.equal(volunteerJoin.get("id"), volunteerId));
			}
			if (partnerId != null) {
				predicates.add(cb.equal(partnerJoin.get("id"), partnerId));
			}
			if (category != null) {
				predicates.add(cb.equal(needJoin.get("category"), category));
			}
			if (area != null && !area.isBlank()) {
				String areaPattern = "%" + area.trim().toLowerCase(Locale.ROOT) + "%";
				predicates.add(cb.or(
					cb.like(cb.lower(needJoin.get("area")), areaPattern),
					cb.like(cb.lower(offerJoin.get("area")), areaPattern)
				));
			}
			if (status != null) {
				predicates.add(cb.equal(root.get("status"), status));
			}

			Expression<LocalDateTime> effectiveDelivery = cb.coalesce(
				root.<LocalDateTime>get("plannedDeliveryAt"),
				root.<LocalDateTime>get("plannedAt")
			);
			if (from != null) {
				predicates.add(cb.greaterThanOrEqualTo(effectiveDelivery, from));
			}
			if (to != null) {
				predicates.add(cb.lessThanOrEqualTo(effectiveDelivery, to));
			}
			if (overdue != null) {
				Predicate isOverduePred = cb.and(
					root.get("status").in(DispatchSupport.ACTIVE_DISPATCH_STATUSES),
					cb.lessThan(effectiveDelivery, now)
				);
				predicates.add(Boolean.TRUE.equals(overdue) ? isOverduePred : cb.not(isOverduePred));
			}

			return cb.and(predicates.toArray(new Predicate[0]));
		};
	}

	private EligibleAllocationDTO toEligibleAllocationDTO(Allocation allocation) {
		AidNeed need = allocation.getNeed();
		ResourceOffer offer = allocation.getOffer();
		PartnerOrganization partner = offer.getPartner();
		DispatchTask dt = allocation.getDispatchTask();

		return new EligibleAllocationDTO(
			allocation.getId(),
			need.getId(),
			offer.getId(),
			offer.getResourceName(),
			need.getCategory(),
			allocation.getAllocatedQty(),
			need.getUnit(),
			partner != null ? partner.getId() : null,
			partner != null ? partner.getName() : null,
			offer.getArea(),
			need.getArea(),
			need.getUrgency(),
			need.getValidUntil(),
			offer.getAvailableFrom(),
			offer.getAvailableUntil(),
			allocation.getStatus(),
			dt != null && dt.getStatus() == DispatchStatus.CANCELLED ? dt.getId() : null
		);
	}

	private User loadCoordinator(String email) {
		String normalized = DispatchSupport.normalizeEmail(email);
		User user = userRepo.findByEmail(normalized)
			.orElseThrow(() -> new ResourceNotFoundException("Authenticated coordinator user not found."));
		if (user.getRole() != Role.COORDINATOR) {
			throw new AccessDeniedException("Only coordinators can manage dispatch tasks.");
		}
		return user;
	}

	private String normalizeOptionalText(String value) {
		return value != null && !value.isBlank() ? value.trim() : null;
	}

	private void validatePagination(int page, int size, LocalDateTime from, LocalDateTime to) {
		if (page < 0) {
			throw new BadRequestException("Page index must be 0 or greater.");
		}
		if (size < 1 || size > MAX_PAGE_SIZE) {
			throw new BadRequestException("Page size must be between 1 and " + MAX_PAGE_SIZE + ".");
		}
		if (from != null && to != null && from.isAfter(to)) {
			throw new BadRequestException("Start date 'from' cannot be after 'to'.");
		}
	}

	private Sort parseAllocationSort(String rawSort) {
		if (rawSort == null || rawSort.isBlank()) {
			return Sort.by(Sort.Direction.DESC, "createdAt");
		}
		String[] parts = rawSort.split(",");
		String field = parts[0].trim();
		if (!Set.of("createdAt", "allocatedQty").contains(field)) {
			throw new BadRequestException("Invalid sort field '" + field + "'. Allowed: createdAt, allocatedQty.");
		}
		Sort.Direction dir = parts.length > 1 && "ASC".equalsIgnoreCase(parts[1].trim())
			? Sort.Direction.ASC
			: Sort.Direction.DESC;
		return Sort.by(dir, field);
	}

	private Sort parseDispatchSort(String rawSort) {
		if (rawSort == null || rawSort.isBlank()) {
			return Sort.by(Sort.Direction.ASC, "plannedDeliveryAt").and(Sort.by(Sort.Direction.DESC, "createdAt"));
		}
		String[] parts = rawSort.split(",");
		String field = parts[0].trim();
		if (!ALLOWED_DISPATCH_SORTS.contains(field)) {
			throw new BadRequestException(
				"Invalid sort field '" + field + "'. Allowed fields: " + String.join(", ", ALLOWED_DISPATCH_SORTS) + "."
			);
		}
		Sort.Direction dir = Sort.Direction.DESC;
		if ("plannedPickupAt".equals(field) || "plannedDeliveryAt".equals(field)) {
			dir = Sort.Direction.ASC;
		}
		if (parts.length > 1 && !parts[1].isBlank()) {
			String rawDir = parts[1].trim().toUpperCase(Locale.ROOT);
			if ("ASC".equals(rawDir)) {
				dir = Sort.Direction.ASC;
			} else if ("DESC".equals(rawDir)) {
				dir = Sort.Direction.DESC;
			} else {
				throw new BadRequestException("Invalid sort direction '" + parts[1] + "'. Allowed: asc, desc.");
			}
		}
		return Sort.by(dir, field);
	}
}
