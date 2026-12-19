package com.relieflink.services;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import com.relieflink.dto.AuditEventDTO;
import com.relieflink.dto.DeliveryDetailsDTO;
import com.relieflink.dto.DeliveryDiscrepancyRequest;
import com.relieflink.dto.DeliveryRequest;
import com.relieflink.dto.DispatchDetailsDTO;
import com.relieflink.dto.PickupRequest;
import com.relieflink.exceptions.BadRequestException;
import com.relieflink.exceptions.ConflictException;
import com.relieflink.exceptions.ResourceNotFoundException;
import com.relieflink.models.Allocation;
import com.relieflink.models.AllocationStatus;
import com.relieflink.models.DeliveryProof;
import com.relieflink.models.DeliveryVerificationStatus;
import com.relieflink.models.DispatchStatus;
import com.relieflink.models.DispatchTask;
import com.relieflink.models.MeasurementUnit;
import com.relieflink.models.NotificationSeverity;
import com.relieflink.models.NotificationType;
import com.relieflink.models.OfferStatus;
import com.relieflink.models.ResourceOffer;
import com.relieflink.models.Role;
import com.relieflink.models.User;
import com.relieflink.repos.AidNeedRepo;
import com.relieflink.repos.AllocationRepo;
import com.relieflink.repos.DeliveryProofRepo;
import com.relieflink.repos.DispatchTaskRepo;
import com.relieflink.repos.ResourceOfferRepo;
import com.relieflink.repos.UserRepo;

@Service
public class DeliveryServiceImpl implements DeliveryService {

	@Autowired
	private DispatchTaskRepo dispatchTaskRepo;

	@Autowired
	private DeliveryProofRepo deliveryProofRepo;

	@Autowired
	private AllocationRepo allocationRepo;

	@Autowired
	private AidNeedRepo aidNeedRepo;

	@Autowired
	private ResourceOfferRepo resourceOfferRepo;

	@Autowired
	private UserRepo userRepo;

	@Autowired
	private DeliveryProofService deliveryProofService;

	@Autowired
	private AuditService auditService;

	@Autowired
	private NotificationService notificationService;

	@Autowired
	private NotificationRecipientService recipientService;

	@Autowired
	private TrackingSessionService trackingSessionService;

	@Override
	@Transactional(isolation = Isolation.READ_COMMITTED)
	public DispatchDetailsDTO confirmPickup(Long taskId, String volunteerEmail, PickupRequest request) {
		User volunteer = loadVolunteer(volunteerEmail);
		DispatchTask taskRef = dispatchTaskRepo.findDetailsById(taskId)
			.orElseThrow(() -> new ResourceNotFoundException("Dispatch task not found with id: " + taskId));

		aidNeedRepo.findByIdForUpdate(taskRef.getAllocation().getNeed().getId())
			.orElseThrow(() -> new ResourceNotFoundException("Community need not found."));
		ResourceOffer offer = resourceOfferRepo.findByIdForUpdate(taskRef.getAllocation().getOffer().getId())
			.orElseThrow(() -> new ResourceNotFoundException("Resource offer not found."));
		Allocation allocation = allocationRepo.findByIdForUpdate(taskRef.getAllocation().getId())
			.orElseThrow(() -> new ResourceNotFoundException("Allocation not found."));
		DispatchTask task = dispatchTaskRepo.findByIdForUpdate(taskId)
			.orElseThrow(() -> new ResourceNotFoundException("Dispatch task not found with id: " + taskId));

		confirmOwnership(task, volunteer, taskId);

		if (task.getStatus() == DispatchStatus.PICKED_UP) {
			throw new ConflictException("Pickup has already been confirmed for Dispatch #" + taskId + ".");
		}
		if (task.getStatus() != DispatchStatus.ACCEPTED) {
			throw new ConflictException(
				"Only ACCEPTED dispatch tasks can be marked as picked up. Current status: "
				+ task.getStatus().name() + "."
			);
		}
		if (allocation.getStatus() != AllocationStatus.DISPATCHED) {
			throw new ConflictException(
				"Underlying allocation #" + allocation.getId() + " is not active (status: "
				+ allocation.getStatus().name() + ")."
			);
		}

		LocalDateTime now = LocalDateTime.now();
		if (offer.getStatus() == OfferStatus.WITHDRAWN || offer.getStatus() == OfferStatus.EXPIRED
				|| offer.getAvailableUntil() == null || !offer.getAvailableUntil().isAfter(now)
				|| (offer.getAvailableFrom() != null && offer.getAvailableFrom().isAfter(now))) {
			throw new ConflictException(
				"Resource offer #" + offer.getId() + " is outside its valid availability period; coordinator resolution required."
			);
		}

		String remarks = (request != null && request.getRemarks() != null && !request.getRemarks().isBlank())
			? request.getRemarks().trim()
			: null;

		task.setStatus(DispatchStatus.PICKED_UP);
		task.setPickedUpAt(now);
		task.setPickupRemarks(remarks);

		DispatchTask saved = dispatchTaskRepo.saveAndFlush(task);
		trackingSessionService.notifyPhaseUpdated(saved, now);

		String remarkDesc = remarks != null ? " Remarks: " + remarks : "";
		auditService.recordEvent(
			volunteer,
			DispatchSupport.ENTITY_TYPE_DISPATCH,
			saved.getId(),
			"RESOURCE_PICKED_UP",
			"Volunteer #" + volunteer.getId() + " (" + volunteer.getName() + ") confirmed pickup of "
				+ allocation.getAllocatedQty() + " " + allocation.getNeed().getUnit()
				+ " (" + offer.getResourceName() + ") for Dispatch #" + saved.getId() + "." + remarkDesc
		);
		notificationService.notifyUsers(
			recipientService.getCoordinatorsForArea(allocation.getNeed().getArea()),
			NotificationType.RESOURCE_PICKED_UP,
			NotificationSeverity.INFO,
			"Resource picked up by volunteer",
			"Volunteer " + volunteer.getName() + " confirmed pickup of " + allocation.getAllocatedQty() + " "
				+ allocation.getNeed().getUnit() + " (" + offer.getResourceName() + ") for Dispatch #" + saved.getId() + ".",
			DispatchSupport.ENTITY_TYPE_DISPATCH,
			saved.getId(),
			"RESOURCE_PICKED_UP:" + saved.getId()
		);
		recipientService.resolvePartnerOwner(offer).ifPresent(owner ->
			notificationService.notifyUser(
				owner,
				NotificationType.RESOURCE_PICKED_UP,
				NotificationSeverity.INFO,
				"Resource picked up from your offer",
				"Volunteer " + volunteer.getName() + " picked up " + allocation.getAllocatedQty() + " "
					+ offer.getUnit() + " from offer '" + offer.getResourceName() + "' (Dispatch #" + saved.getId() + ").",
				DispatchSupport.ENTITY_TYPE_DISPATCH,
				saved.getId(),
				"RESOURCE_PICKED_UP:" + saved.getId()
			)
		);

		DispatchTask refreshed = dispatchTaskRepo.findDetailsById(saved.getId()).orElse(saved);
		List<AuditEventDTO> history = auditService.getEntityHistory(DispatchSupport.ENTITY_TYPE_DISPATCH, saved.getId());
		return DispatchSupport.toDetailsDTO(refreshed, history, true, LocalDateTime.now());
	}

	@Override
	@Transactional(isolation = Isolation.READ_COMMITTED)
	public DispatchDetailsDTO recordDelivery(Long taskId, String volunteerEmail, DeliveryRequest request) {
		User volunteer = loadVolunteer(volunteerEmail);
		if (request == null || request.getDeliveredQty() == null) {
			throw new BadRequestException("Delivered quantity is required.");
		}

		DispatchTask taskRef = dispatchTaskRepo.findDetailsById(taskId)
			.orElseThrow(() -> new ResourceNotFoundException("Dispatch task not found with id: " + taskId));

		aidNeedRepo.findByIdForUpdate(taskRef.getAllocation().getNeed().getId())
			.orElseThrow(() -> new ResourceNotFoundException("Community need not found."));
		resourceOfferRepo.findByIdForUpdate(taskRef.getAllocation().getOffer().getId())
			.orElseThrow(() -> new ResourceNotFoundException("Resource offer not found."));
		Allocation allocation = allocationRepo.findByIdForUpdate(taskRef.getAllocation().getId())
			.orElseThrow(() -> new ResourceNotFoundException("Allocation not found."));
		DispatchTask task = dispatchTaskRepo.findByIdForUpdate(taskId)
			.orElseThrow(() -> new ResourceNotFoundException("Dispatch task not found with id: " + taskId));

		confirmOwnership(task, volunteer, taskId);

		if (task.getStatus() == DispatchStatus.DELIVERED || task.getStatus() == DispatchStatus.CONFIRMED) {
			throw new ConflictException(
				"Delivery has already been recorded for Dispatch #" + taskId + " (status: " + task.getStatus().name() + ")."
			);
		}
		if (task.getStatus() != DispatchStatus.PICKED_UP) {
			throw new ConflictException(
				"Delivery can only be recorded after physical pickup (PICKED_UP). Current status: "
				+ task.getStatus().name() + "."
			);
		}
		if (allocation.getStatus() != AllocationStatus.DISPATCHED) {
			throw new ConflictException(
				"Underlying allocation #" + allocation.getId() + " is not active (status: "
				+ allocation.getStatus().name() + ")."
			);
		}

		MeasurementUnit unit = NeedValidationSupport.validateUnit(allocation.getNeed().getUnit());
		BigDecimal deliveredQty = NeedValidationSupport.validateQuantity(request.getDeliveredQty(), unit);

		if (deliveredQty.compareTo(allocation.getAllocatedQty()) > 0) {
			throw new BadRequestException(
				"Reported delivered quantity (" + deliveredQty + " " + unit.name()
				+ ") cannot exceed allocated quantity (" + allocation.getAllocatedQty() + " " + unit.name() + ")."
			);
		}
		if (deliveredQty.compareTo(allocation.getAllocatedQty()) < 0) {
			throw new ConflictException(
				"Delivered quantity (" + deliveredQty + " " + unit.name()
				+ ") is less than the allocated quantity (" + allocation.getAllocatedQty() + " " + unit.name()
				+ "). Partial or short delivery must be submitted through the discrepancy workflow."
			);
		}

		LocalDateTime now = LocalDateTime.now();
		if (task.getPickedUpAt() != null && now.isBefore(task.getPickedUpAt())) {
			throw new ConflictException("Delivery timestamp cannot precede physical pickup timestamp.");
		}

		String remarks = (request.getRemarks() != null && !request.getRemarks().isBlank())
			? request.getRemarks().trim()
			: null;

		task.setStatus(DispatchStatus.DELIVERED);
		task.setDeliveredAt(now);
		task.setReportedDeliveredQty(deliveredQty);
		task.setDeliveryRemarks(remarks);
		DispatchTask savedTask = dispatchTaskRepo.saveAndFlush(task);
		trackingSessionService.completeSessionOnDelivery(savedTask, volunteer, now);

		DeliveryProof proof = deliveryProofRepo.findByDispatchIdForUpdate(taskId).orElse(null);
		if (proof == null) {
			proof = new DeliveryProof();
			proof.setDispatch(savedTask);
			proof.setVerificationStatus(DeliveryVerificationStatus.PENDING);
			deliveryProofRepo.saveAndFlush(proof);
		}

		LocalDateTime deadline = DispatchSupport.effectiveDeliveryDeadline(savedTask);
		String lateNote = deadline != null && now.isAfter(deadline)
			? " (Delivered after planned deadline " + deadline + ")"
			: "";

		auditService.recordEvent(
			volunteer,
			DispatchSupport.ENTITY_TYPE_DISPATCH,
			savedTask.getId(),
			"RESOURCE_DELIVERED",
			"Volunteer #" + volunteer.getId() + " (" + volunteer.getName() + ") recorded delivery of "
				+ deliveredQty + " " + unit.name() + " for Dispatch #" + savedTask.getId()
				+ " — awaiting verification." + lateNote
		);
		notificationService.notifyUsers(
			recipientService.getCoordinatorsForArea(allocation.getNeed().getArea()),
			NotificationType.DELIVERY_AWAITING_VERIFICATION,
			NotificationSeverity.WARNING,
			"Delivery reported — verification required",
			"Volunteer " + volunteer.getName() + " recorded delivery of " + deliveredQty + " " + unit.name()
				+ " for Dispatch #" + savedTask.getId() + ". Verify or generate an acknowledgement code.",
			DispatchSupport.ENTITY_TYPE_DISPATCH,
			savedTask.getId(),
			"DELIVERY_AWAITING_VERIFICATION:" + savedTask.getId()
		);
		recipientService.resolvePartnerOwner(allocation.getOffer()).ifPresent(owner ->
			notificationService.notifyUser(
				owner,
				NotificationType.DELIVERY_REPORTED,
				NotificationSeverity.INFO,
				"Resource delivery reported",
				"Delivery of " + deliveredQty + " " + unit.name() + " for Dispatch #" + savedTask.getId()
					+ " was reported and is awaiting verification.",
				DispatchSupport.ENTITY_TYPE_DISPATCH,
				savedTask.getId(),
				"DELIVERY_REPORTED:" + savedTask.getId()
			)
		);

		DispatchTask refreshed = dispatchTaskRepo.findDetailsById(savedTask.getId()).orElse(savedTask);
		List<AuditEventDTO> history = auditService.getEntityHistory(DispatchSupport.ENTITY_TYPE_DISPATCH, savedTask.getId());
		return DispatchSupport.toDetailsDTO(refreshed, history, true, LocalDateTime.now());
	}

	@Override
	@Transactional(isolation = Isolation.READ_COMMITTED)
	public DeliveryDetailsDTO reportDiscrepancy(
			Long taskId,
			String volunteerEmail,
			DeliveryDiscrepancyRequest request) {
		User volunteer = loadVolunteer(volunteerEmail);
		if (request == null || request.getIssueType() == null) {
			throw new BadRequestException("Discrepancy issue type is required.");
		}
		if (request.getRemarks() == null || request.getRemarks().isBlank()) {
			throw new BadRequestException("Discrepancy remarks are required.");
		}

		DispatchTask taskRef = dispatchTaskRepo.findDetailsById(taskId)
			.orElseThrow(() -> new ResourceNotFoundException("Dispatch task not found with id: " + taskId));

		aidNeedRepo.findByIdForUpdate(taskRef.getAllocation().getNeed().getId())
			.orElseThrow(() -> new ResourceNotFoundException("Community need not found."));
		resourceOfferRepo.findByIdForUpdate(taskRef.getAllocation().getOffer().getId())
			.orElseThrow(() -> new ResourceNotFoundException("Resource offer not found."));
		Allocation allocation = allocationRepo.findByIdForUpdate(taskRef.getAllocation().getId())
			.orElseThrow(() -> new ResourceNotFoundException("Allocation not found."));
		DispatchTask task = dispatchTaskRepo.findByIdForUpdate(taskId)
			.orElseThrow(() -> new ResourceNotFoundException("Dispatch task not found with id: " + taskId));

		confirmOwnership(task, volunteer, taskId);

		if (task.getStatus() != DispatchStatus.PICKED_UP && task.getStatus() != DispatchStatus.DELIVERED) {
			throw new ConflictException(
				"Discrepancies can only be reported for PICKED_UP or unconfirmed DELIVERED tasks. Current status: "
				+ task.getStatus().name() + "."
			);
		}
		if (allocation.getStatus() != AllocationStatus.DISPATCHED) {
			throw new ConflictException(
				"Underlying allocation #" + allocation.getId() + " is in status " + allocation.getStatus().name() + "."
			);
		}

		DeliveryProof existingProof = deliveryProofRepo.findByDispatchIdForUpdate(taskId).orElse(null);
		if (existingProof != null && existingProof.getVerificationStatus() == DeliveryVerificationStatus.VERIFIED) {
			throw new ConflictException("Cannot report a discrepancy after delivery has already been verified.");
		}

		if (request.getActualDeliveredQty() != null) {
			if (request.getActualDeliveredQty().compareTo(BigDecimal.ZERO) < 0
					|| request.getActualDeliveredQty().compareTo(allocation.getAllocatedQty()) > 0) {
				throw new BadRequestException(
					"Actual delivered quantity must be between 0 and allocated quantity ("
					+ allocation.getAllocatedQty() + ")."
				);
			}
		}

		LocalDateTime now = LocalDateTime.now();
		task.setHasDiscrepancy(true);
		task.setDiscrepancyResolved(false);
		task.setDiscrepancyType(request.getIssueType());
		task.setDiscrepancyActualQty(request.getActualDeliveredQty());
		task.setDiscrepancyRemarks(request.getRemarks().trim());
		task.setDiscrepancyReportedAt(now);
		dispatchTaskRepo.saveAndFlush(task);

		if (existingProof == null) {
			DeliveryProof proof = new DeliveryProof();
			proof.setDispatch(task);
			proof.setVerificationStatus(DeliveryVerificationStatus.PENDING);
			deliveryProofRepo.saveAndFlush(proof);
		}

		String actualQtyText = request.getActualDeliveredQty() != null
			? " (reported actual qty: " + request.getActualDeliveredQty() + " " + allocation.getNeed().getUnit() + ")"
			: "";

		auditService.recordEvent(
			volunteer,
			DispatchSupport.ENTITY_TYPE_DISPATCH,
			task.getId(),
			"DELIVERY_DISCREPANCY_REPORTED",
			"Volunteer #" + volunteer.getId() + " reported " + request.getIssueType().name()
				+ " on Dispatch #" + task.getId() + actualQtyText + ". Remarks: " + request.getRemarks().trim()
		);
		notificationService.notifyUsers(
			recipientService.getCoordinatorsForArea(allocation.getNeed().getArea()),
			NotificationType.DELIVERY_DISCREPANCY_REPORTED,
			NotificationSeverity.CRITICAL,
			"Delivery discrepancy reported",
			"Volunteer " + volunteer.getName() + " reported " + request.getIssueType().name()
				+ " on Dispatch #" + task.getId() + actualQtyText + ".",
			DispatchSupport.ENTITY_TYPE_DISPATCH,
			task.getId(),
			"DELIVERY_DISCREPANCY_REPORTED:" + task.getId() + ":" + System.nanoTime()
		);

		return deliveryProofService.getCoordinatorDeliveryDetails(taskId);
	}

	private void confirmOwnership(DispatchTask task, User volunteer, Long taskId) {
		if (task.getVolunteer() == null || !task.getVolunteer().getId().equals(volunteer.getId())) {
			throw new AccessDeniedException("You are not assigned to dispatch task #" + taskId + ".");
		}
	}

	private User loadVolunteer(String email) {
		User user = userRepo.findByEmail(DispatchSupport.normalizeEmail(email))
			.orElseThrow(() -> new ResourceNotFoundException("Authenticated volunteer user not found."));
		if (user.getRole() != Role.VOLUNTEER) {
			throw new AccessDeniedException("Only users with the VOLUNTEER role can perform delivery actions.");
		}
		return user;
	}
}
