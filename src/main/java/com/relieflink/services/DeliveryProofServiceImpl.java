package com.relieflink.services;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import com.relieflink.dto.AuditEventDTO;
import com.relieflink.dto.ContributionDTO;
import com.relieflink.dto.DeliveryDetailsDTO;
import com.relieflink.dto.DeliveryProofRequest;
import com.relieflink.dto.DeliveryRejectionRequest;
import com.relieflink.dto.DeliveryReviewRequest;
import com.relieflink.dto.DispatchResponse;
import com.relieflink.dto.FulfilmentSummaryDTO;
import com.relieflink.dto.PagedResponse;
import com.relieflink.dto.QuantitySummaryDTO;
import com.relieflink.dto.ReviewRequestDTO;
import com.relieflink.exceptions.BadRequestException;
import com.relieflink.exceptions.ConflictException;
import com.relieflink.exceptions.PayloadTooLargeException;
import com.relieflink.exceptions.ResourceNotFoundException;
import com.relieflink.exceptions.UnsupportedMediaTypeException;
import com.relieflink.models.AidNeed;
import com.relieflink.models.Allocation;
import com.relieflink.models.AllocationStatus;
import com.relieflink.models.CoordinatorAreaSupport;
import com.relieflink.models.DeliveryProof;
import com.relieflink.models.DeliveryVerificationStatus;
import com.relieflink.models.DispatchStatus;
import com.relieflink.models.DispatchTask;
import com.relieflink.models.NotificationSeverity;
import com.relieflink.models.NotificationType;
import com.relieflink.models.PartnerOrganization;
import com.relieflink.models.ResourceOffer;
import com.relieflink.models.Role;
import com.relieflink.models.User;
import com.relieflink.models.VerificationMethod;
import com.relieflink.repos.AidNeedRepo;
import com.relieflink.repos.AllocationRepo;
import com.relieflink.repos.DeliveryProofRepo;
import com.relieflink.repos.DispatchTaskRepo;
import com.relieflink.repos.PartnerRepo;
import com.relieflink.repos.ResourceOfferRepo;
import com.relieflink.repos.UserRepo;

import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Predicate;

@Service
public class DeliveryProofServiceImpl implements DeliveryProofService {

	private static final int MAX_PAGE_SIZE = 50;
	private static final Set<String> ALLOWED_CONTENT_TYPES = Set.of(
		"image/jpeg",
		"image/jpg",
		"image/png",
		"application/pdf"
	);
	private static final Set<String> ALLOWED_EXTENSIONS = Set.of(".jpg", ".jpeg", ".png", ".pdf");
	private static final Set<String> ALLOWED_DELIVERY_SORTS = Set.of("deliveredAt", "createdAt", "updatedAt");
	private static final Set<String> ALLOWED_CONTRIBUTION_SORTS = Set.of("confirmedAt", "deliveredAt", "allocatedQty");

	@Value("${app.evidence.storage-dir:./uploads/delivery-evidence}")
	private String storageDir;

	@Value("${app.evidence.max-file-bytes:5242880}")
	private long maxFileBytes;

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
	private PartnerRepo partnerRepo;

	@Autowired
	private UserRepo userRepo;

	@Autowired
	private FulfilmentService fulfilmentService;

	@Autowired
	private QuantityAccountingService quantityAccountingService;

	@Autowired
	private AuditService auditService;

	@Autowired
	private NotificationService notificationService;

	@Autowired
	private NotificationRecipientService recipientService;

	@Override
	@Transactional(isolation = Isolation.READ_COMMITTED)
	public DeliveryDetailsDTO submitDeliveryProof(
			Long taskId,
			String volunteerEmail,
			DeliveryProofRequest request,
			MultipartFile file) {
		User volunteer = loadUser(volunteerEmail, Role.VOLUNTEER, "Only assigned volunteers can submit delivery evidence.");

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

		if (task.getVolunteer() == null || !task.getVolunteer().getId().equals(volunteer.getId())) {
			throw new AccessDeniedException("You are not assigned to dispatch task #" + taskId + ".");
		}
		if (task.getStatus() == DispatchStatus.CONFIRMED) {
			throw new ConflictException("Delivery has already been verified and confirmed for Dispatch #" + taskId + ".");
		}
		if (task.getStatus() != DispatchStatus.DELIVERED) {
			throw new ConflictException(
				"Delivery evidence can only be submitted after reporting delivery (DELIVERED). Current status: "
				+ task.getStatus().name() + "."
			);
		}
		if (allocation.getStatus() != AllocationStatus.DISPATCHED) {
			throw new ConflictException("Allocation #" + allocation.getId() + " is not in DISPATCHED state.");
		}

		DeliveryProof proof = deliveryProofRepo.findByDispatchIdForUpdate(taskId)
			.orElseGet(() -> {
				DeliveryProof created = new DeliveryProof();
				created.setDispatch(task);
				created.setVerificationStatus(DeliveryVerificationStatus.PENDING);
				return created;
			});

		if (proof.getVerificationStatus() == DeliveryVerificationStatus.VERIFIED) {
			throw new ConflictException("Verified delivery proof cannot be overwritten.");
		}

		String remarks = request != null ? normalizeOptional(request.getRemarks()) : null;
		String ackNotes = request != null ? normalizeOptional(request.getAcknowledgementNotes()) : null;
		String proofUrl = request != null ? normalizeOptional(request.getProofUrl()) : null;
		boolean hasFile = file != null && !file.isEmpty();

		if (remarks == null && ackNotes == null && proofUrl == null && !hasFile) {
			throw new BadRequestException(
				"At least one form of delivery evidence (remarks, acknowledgement notes, proof reference, or file) is required."
			);
		}
		if (proofUrl != null) {
			String lower = proofUrl.toLowerCase(Locale.ROOT);
			if (lower.startsWith("javascript:") || lower.startsWith("data:") || lower.startsWith("file:")) {
				throw new BadRequestException("Unsupported proof reference URL scheme.");
			}
		}

		if (hasFile) {
			StoredFileMeta stored = validateAndStoreFile(file);
			proof.setEvidenceFileName(stored.storedFileName());
			proof.setEvidenceContentType(stored.contentType());
			if (proofUrl == null) {
				proof.setProofUrl("/api/coordinator/deliveries/" + taskId + "/evidence");
			} else {
				proof.setProofUrl(proofUrl);
			}
		} else if (proofUrl != null) {
			proof.setProofUrl(proofUrl);
		}

		boolean resubmission = proof.getVerificationStatus() == DeliveryVerificationStatus.REJECTED;
		LocalDateTime now = LocalDateTime.now();

		if (remarks != null) {
			proof.setRemarks(remarks);
		}
		if (ackNotes != null) {
			proof.setAcknowledgementNotes(ackNotes);
		}
		proof.setSubmittedBy(volunteer);
		proof.setSubmittedAt(now);
		proof.setVerificationStatus(DeliveryVerificationStatus.UNDER_REVIEW);
		deliveryProofRepo.saveAndFlush(proof);

		String action = resubmission ? "DELIVERY_PROOF_RESUBMITTED" : "DELIVERY_PROOF_SUBMITTED";
		String description = resubmission
			? "Volunteer #" + volunteer.getId() + " (" + volunteer.getName()
				+ ") resubmitted corrected delivery evidence for Dispatch #" + taskId + " (UNDER_REVIEW)."
			: "Volunteer #" + volunteer.getId() + " (" + volunteer.getName()
				+ ") submitted delivery evidence for Dispatch #" + taskId + " (UNDER_REVIEW).";

		auditService.recordEvent(
			volunteer,
			DispatchSupport.ENTITY_TYPE_DISPATCH,
			taskId,
			action,
			description
		);
		notificationService.notifyUsers(
			recipientService.getCoordinatorsForArea(task.getAllocation().getNeed().getArea()),
			NotificationType.DELIVERY_AWAITING_VERIFICATION,
			NotificationSeverity.WARNING,
			resubmission ? "Delivery evidence resubmitted" : "Delivery evidence submitted",
			"Volunteer " + volunteer.getName()
				+ (resubmission ? " resubmitted" : " submitted")
				+ " delivery evidence for Dispatch #" + taskId + " awaiting verification.",
			DispatchSupport.ENTITY_TYPE_DISPATCH,
			taskId,
			action + ":" + taskId + ":" + System.nanoTime()
		);

		return getVolunteerDeliveryDetails(taskId, volunteerEmail);
	}

	@Override
	@Transactional(isolation = Isolation.READ_COMMITTED)
	public DeliveryDetailsDTO requestCoordinatorReview(
			Long taskId,
			String volunteerEmail,
			ReviewRequestDTO request) {
		User volunteer = loadUser(volunteerEmail, Role.VOLUNTEER, "Only assigned volunteers can request coordinator review.");
		if (request == null || request.getReason() == null || request.getReason().isBlank()) {
			throw new BadRequestException("Review request reason is required.");
		}
		String reason = request.getReason().trim();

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

		if (task.getVolunteer() == null || !task.getVolunteer().getId().equals(volunteer.getId())) {
			throw new AccessDeniedException("You are not assigned to dispatch task #" + taskId + ".");
		}
		if (task.getStatus() == DispatchStatus.CONFIRMED) {
			throw new ConflictException("Delivery has already been confirmed for Dispatch #" + taskId + ".");
		}
		if (task.getStatus() != DispatchStatus.DELIVERED) {
			throw new ConflictException(
				"Coordinator review can only be requested after delivery is reported (DELIVERED)."
			);
		}
		if (allocation.getStatus() != AllocationStatus.DISPATCHED) {
			throw new ConflictException("Underlying allocation #" + allocation.getId() + " is not active.");
		}

		DeliveryProof proof = deliveryProofRepo.findByDispatchIdForUpdate(taskId)
			.orElseGet(() -> {
				DeliveryProof created = new DeliveryProof();
				created.setDispatch(task);
				return created;
			});

		if (proof.getVerificationStatus() == DeliveryVerificationStatus.VERIFIED) {
			throw new ConflictException("Delivery is already verified for Dispatch #" + taskId + ".");
		}

		LocalDateTime now = LocalDateTime.now();
		proof.setSubmittedBy(volunteer);
		proof.setSubmittedAt(now);
		proof.setReviewRequestReason(reason);
		proof.setVerificationStatus(DeliveryVerificationStatus.UNDER_REVIEW);
		deliveryProofRepo.saveAndFlush(proof);

		auditService.recordEvent(
			volunteer,
			DispatchSupport.ENTITY_TYPE_DISPATCH,
			taskId,
			"DELIVERY_REVIEW_REQUESTED",
			"Volunteer #" + volunteer.getId() + " (" + volunteer.getName()
				+ ") requested manual coordinator review for Dispatch #" + taskId + ". Reason: " + reason
		);
		notificationService.notifyUsers(
			recipientService.getCoordinatorsForArea(task.getAllocation().getNeed().getArea()),
			NotificationType.DELIVERY_AWAITING_VERIFICATION,
			NotificationSeverity.WARNING,
			"Coordinator verification requested",
			"Volunteer " + volunteer.getName() + " requested manual verification for Dispatch #"
				+ taskId + ". Reason: " + reason,
			DispatchSupport.ENTITY_TYPE_DISPATCH,
			taskId,
			"DELIVERY_REVIEW_REQUESTED:" + taskId + ":" + System.nanoTime()
		);

		return getVolunteerDeliveryDetails(taskId, volunteerEmail);
	}

	@Override
	@Transactional(readOnly = true)
	public PagedResponse<DispatchResponse> getCoordinatorDeliveries(
			String coordinatorEmail,
			boolean pendingOnly,
			String search,
			DeliveryVerificationStatus verificationStatus,
			VerificationMethod verificationMethod,
			Long volunteerId,
			Long partnerId,
			String category,
			String area,
			LocalDateTime deliveredFrom,
			LocalDateTime deliveredTo,
			LocalDateTime verifiedFrom,
			LocalDateTime verifiedTo,
			Boolean hasDiscrepancy,
			int page,
			int size,
			String sort) {
		User coordinator = loadUser(coordinatorEmail, Role.COORDINATOR, "Only coordinators can view deliveries.");
		validatePagination(page, size, deliveredFrom, deliveredTo);
		validateDates(verifiedFrom, verifiedTo);

		List<String> assignedAreaKeys = CoordinatorAreaSupport.normalizedAreaKeys(coordinator);
		if (assignedAreaKeys.isEmpty()) {
			return new PagedResponse<>(List.of(), page, size, 0L, 0, true, true);
		}

		Sort sortOrder = parseDeliverySort(sort, pendingOnly);
		Pageable pageable = PageRequest.of(page, size, sortOrder);

		String normalizedCategory = (category != null && !category.isBlank())
			? NeedValidationSupport.validateCategory(category)
			: null;

		LocalDateTime now = LocalDateTime.now();
		Specification<DispatchTask> spec = buildDeliverySpecification(
			assignedAreaKeys,
			pendingOnly,
			search,
			verificationStatus,
			verificationMethod,
			volunteerId,
			partnerId,
			normalizedCategory,
			area,
			deliveredFrom,
			deliveredTo,
			verifiedFrom,
			verifiedTo,
			hasDiscrepancy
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
	public DeliveryDetailsDTO getCoordinatorDeliveryDetails(String coordinatorEmail, Long dispatchId) {
		User coordinator = loadUser(coordinatorEmail, Role.COORDINATOR, "Only coordinators can view delivery details.");
		DispatchTask task = dispatchTaskRepo.findDetailsById(dispatchId)
			.orElseThrow(() -> new ResourceNotFoundException("Dispatch task not found with id: " + dispatchId));
		CoordinatorAreaSupport.requireAreaAccess(
			coordinator,
			task.getAllocation().getNeed().getArea(),
			"view delivery details"
		);
		return buildDeliveryDetailsDTO(task, false);
	}

	@Override
	@Transactional(readOnly = true)
	public DeliveryDetailsDTO getCoordinatorDeliveryDetails(Long dispatchId) {
		DispatchTask task = dispatchTaskRepo.findDetailsById(dispatchId)
			.orElseThrow(() -> new ResourceNotFoundException("Dispatch task not found with id: " + dispatchId));
		return buildDeliveryDetailsDTO(task, false);
	}

	@Override
	@Transactional(readOnly = true)
	public DeliveryDetailsDTO getVolunteerDeliveryDetails(Long dispatchId, String volunteerEmail) {
		User volunteer = loadUser(volunteerEmail, Role.VOLUNTEER, "Only volunteers can view their delivery details.");
		DispatchTask task = dispatchTaskRepo.findOwnedDetailsById(dispatchId, volunteer.getId())
			.orElseThrow(() -> new ResourceNotFoundException("Dispatch task not found with id: " + dispatchId));
		return buildDeliveryDetailsDTO(task, true);
	}

	@Override
	@Transactional(isolation = Isolation.READ_COMMITTED)
	public DeliveryDetailsDTO confirmDelivery(
			Long dispatchId,
			String coordinatorEmail,
			DeliveryReviewRequest request) {
		User coordinator = loadUser(coordinatorEmail, Role.COORDINATOR, "Only coordinators can confirm deliveries.");
		if (request == null || request.getReviewRemarks() == null || request.getReviewRemarks().isBlank()) {
			throw new BadRequestException("Review remarks are required to confirm delivery.");
		}
		String reviewRemarks = request.getReviewRemarks().trim();

		DispatchTask taskRef = dispatchTaskRepo.findDetailsById(dispatchId)
			.orElseThrow(() -> new ResourceNotFoundException("Dispatch task not found with id: " + dispatchId));

		AidNeed need = aidNeedRepo.findByIdForUpdate(taskRef.getAllocation().getNeed().getId())
			.orElseThrow(() -> new ResourceNotFoundException("Community need not found."));
		CoordinatorAreaSupport.requireAreaAccess(coordinator, need.getArea(), "confirm deliveries");
		ResourceOffer offer = resourceOfferRepo.findByIdForUpdate(taskRef.getAllocation().getOffer().getId())
			.orElseThrow(() -> new ResourceNotFoundException("Resource offer not found."));
		Allocation allocation = allocationRepo.findByIdForUpdate(taskRef.getAllocation().getId())
			.orElseThrow(() -> new ResourceNotFoundException("Allocation not found."));
		DispatchTask task = dispatchTaskRepo.findByIdForUpdate(dispatchId)
			.orElseThrow(() -> new ResourceNotFoundException("Dispatch task not found with id: " + dispatchId));

		if (task.getStatus() == DispatchStatus.CONFIRMED) {
			throw new ConflictException("Delivery for Dispatch #" + dispatchId + " has already been confirmed.");
		}
		if (task.getStatus() != DispatchStatus.DELIVERED) {
			throw new ConflictException(
				"Only DELIVERED tasks can be confirmed. Current status: " + task.getStatus().name() + "."
			);
		}
		if (task.isHasDiscrepancy() && !task.isDiscrepancyResolved()) {
			throw new ConflictException(
				"Dispatch #" + dispatchId + " has an unresolved delivery discrepancy and cannot be confirmed."
			);
		}

		DeliveryProof proof = deliveryProofRepo.findByDispatchIdForUpdate(dispatchId)
			.orElseThrow(() -> new ConflictException(
				"Cannot confirm delivery without submitted delivery evidence or a review request."
			));

		if (proof.getVerificationStatus() == DeliveryVerificationStatus.VERIFIED) {
			throw new ConflictException("Delivery evidence has already been verified.");
		}
		if (proof.getVerificationStatus() == DeliveryVerificationStatus.REJECTED) {
			throw new ConflictException(
				"Rejected evidence must be resubmitted by the volunteer before confirmation."
			);
		}
		if (!hasAdequateEvidence(proof)) {
			throw new ConflictException(
				"Cannot confirm delivery manually until the volunteer submits delivery evidence or requests coordinator review."
			);
		}

		LocalDateTime now = LocalDateTime.now();
		fulfilmentService.confirmVerifiedFulfilment(
			task,
			proof,
			allocation,
			need,
			offer,
			coordinator,
			VerificationMethod.COORDINATOR_REVIEW,
			reviewRemarks,
			now
		);

		return getCoordinatorDeliveryDetails(dispatchId);
	}

	@Override
	@Transactional(isolation = Isolation.READ_COMMITTED)
	public DeliveryDetailsDTO rejectDeliveryEvidence(
			Long dispatchId,
			String coordinatorEmail,
			DeliveryRejectionRequest request) {
		User coordinator = loadUser(coordinatorEmail, Role.COORDINATOR, "Only coordinators can reject delivery evidence.");
		if (request == null || request.getReason() == null || request.getReason().isBlank()) {
			throw new BadRequestException("Rejection reason is required.");
		}
		String reason = request.getReason().trim();

		DispatchTask taskRef = dispatchTaskRepo.findDetailsById(dispatchId)
			.orElseThrow(() -> new ResourceNotFoundException("Dispatch task not found with id: " + dispatchId));

		AidNeed rejectNeed = aidNeedRepo.findByIdForUpdate(taskRef.getAllocation().getNeed().getId())
			.orElseThrow(() -> new ResourceNotFoundException("Community need not found."));
		CoordinatorAreaSupport.requireAreaAccess(coordinator, rejectNeed.getArea(), "reject delivery evidence");
		resourceOfferRepo.findByIdForUpdate(taskRef.getAllocation().getOffer().getId())
			.orElseThrow(() -> new ResourceNotFoundException("Resource offer not found."));
		allocationRepo.findByIdForUpdate(taskRef.getAllocation().getId())
			.orElseThrow(() -> new ResourceNotFoundException("Allocation not found."));
		DispatchTask task = dispatchTaskRepo.findByIdForUpdate(dispatchId)
			.orElseThrow(() -> new ResourceNotFoundException("Dispatch task not found with id: " + dispatchId));

		if (task.getStatus() == DispatchStatus.CONFIRMED) {
			throw new ConflictException("Verified and confirmed deliveries cannot be rejected.");
		}
		if (task.getStatus() != DispatchStatus.DELIVERED) {
			throw new ConflictException(
				"Only DELIVERED tasks can have evidence rejected. Current status: " + task.getStatus().name() + "."
			);
		}

		DeliveryProof proof = deliveryProofRepo.findByDispatchIdForUpdate(dispatchId)
			.orElseThrow(() -> new ConflictException("No submitted delivery evidence exists to reject."));

		if (proof.getVerificationStatus() == DeliveryVerificationStatus.VERIFIED) {
			throw new ConflictException("Verified delivery evidence cannot be rejected.");
		}
		if (proof.getVerificationStatus() != DeliveryVerificationStatus.UNDER_REVIEW
				&& !hasAdequateEvidence(proof)) {
			throw new ConflictException("Submitted delivery evidence is required before rejecting.");
		}

		LocalDateTime now = LocalDateTime.now();
		proof.setVerificationStatus(DeliveryVerificationStatus.REJECTED);
		proof.setReviewedBy(coordinator);
		proof.setReviewedAt(now);
		proof.setRejectionReason(reason);
		proof.setAcknowledgementCodeHash(null);
		deliveryProofRepo.saveAndFlush(proof);

		auditService.recordEvent(
			coordinator,
			DispatchSupport.ENTITY_TYPE_DISPATCH,
			dispatchId,
			"DELIVERY_PROOF_REJECTED",
			"Coordinator " + coordinator.getName() + " rejected delivery evidence for Dispatch #"
				+ dispatchId + ". Reason: " + reason
		);
		recipientService.resolveAssignedVolunteer(task).ifPresent(assignedVolunteer ->
			notificationService.notifyUser(
				assignedVolunteer,
				NotificationType.DELIVERY_EVIDENCE_REJECTED,
				NotificationSeverity.CRITICAL,
				"Delivery evidence rejected",
				"Your delivery evidence for Dispatch #" + dispatchId
					+ " was rejected and requires correction. Reason: " + reason,
				DispatchSupport.ENTITY_TYPE_DISPATCH,
				dispatchId,
				"DELIVERY_EVIDENCE_REJECTED:" + dispatchId + ":" + System.nanoTime()
			)
		);

		return getCoordinatorDeliveryDetails(dispatchId);
	}

	@Override
	@Transactional(readOnly = true)
	public PagedResponse<ContributionDTO> getPartnerContributions(
			String partnerEmail,
			String search,
			String category,
			Long offerId,
			String area,
			LocalDateTime from,
			LocalDateTime to,
			int page,
			int size,
			String sort) {
		User partnerUser = loadUser(partnerEmail, Role.PARTNER, "Only partners can view organization contributions.");
		PartnerOrganization org = partnerRepo.findByUserId(partnerUser.getId())
			.orElseThrow(() -> new ResourceNotFoundException(
				"Partner organization profile has not been registered yet. Please register your organization first."
			));

		validatePagination(page, size, from, to);
		Sort sortOrder = parseContributionSort(sort);
		Pageable pageable = PageRequest.of(page, size, sortOrder);

		String normalizedCategory = (category != null && !category.isBlank())
			? NeedValidationSupport.validateCategory(category)
			: null;

		Specification<Allocation> spec = buildContributionSpecification(
			org.getId(),
			search,
			normalizedCategory,
			offerId,
			area,
			from,
			to
		);

		Page<Allocation> resultPage = allocationRepo.findAll(spec, pageable);
		List<ContributionDTO> content = resultPage.getContent().stream()
			.map(this::toContributionDTO)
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
	public EvidenceResource loadEvidenceFile(Long dispatchId, String requesterEmail) {
		User requester = userRepo.findByEmail(DispatchSupport.normalizeEmail(requesterEmail))
			.orElseThrow(() -> new ResourceNotFoundException("Authenticated user not found."));
		DispatchTask task = dispatchTaskRepo.findDetailsById(dispatchId)
			.orElseThrow(() -> new ResourceNotFoundException("Dispatch task not found with id: " + dispatchId));

		boolean isCoordinator = requester.getRole() == Role.COORDINATOR;
		boolean isOwningVolunteer = requester.getRole() == Role.VOLUNTEER
			&& task.getVolunteer() != null
			&& task.getVolunteer().getId().equals(requester.getId());

		if (!isCoordinator && !isOwningVolunteer) {
			throw new AccessDeniedException("You do not have permission to access this delivery evidence file.");
		}
		if (isCoordinator) {
			CoordinatorAreaSupport.requireAreaAccess(
				requester,
				task.getAllocation().getNeed().getArea(),
				"download delivery evidence files"
			);
		}

		DeliveryProof proof = task.getDeliveryProof();
		if (proof == null || proof.getEvidenceFileName() == null || proof.getEvidenceFileName().isBlank()) {
			throw new ResourceNotFoundException("No uploaded evidence file found for Dispatch #" + dispatchId + ".");
		}

		try {
			Path root = Paths.get(storageDir).toAbsolutePath().normalize();
			Path filePath = root.resolve(proof.getEvidenceFileName()).normalize();
			if (!filePath.startsWith(root) || !Files.exists(filePath)) {
				throw new ResourceNotFoundException("Evidence file is not available.");
			}
			byte[] bytes = Files.readAllBytes(filePath);
			String contentType = proof.getEvidenceContentType() != null
				? proof.getEvidenceContentType()
				: "application/octet-stream";
			return new EvidenceResource(bytes, contentType, proof.getEvidenceFileName());
		} catch (IOException ex) {
			throw new ResourceNotFoundException("Unable to read stored evidence file.");
		}
	}

	private StoredFileMeta validateAndStoreFile(MultipartFile file) {
		if (file.getSize() > maxFileBytes) {
			throw new PayloadTooLargeException(
				"Evidence file exceeds maximum permitted size of " + maxFileBytes + " bytes."
			);
		}
		String contentType = file.getContentType() != null ? file.getContentType().toLowerCase(Locale.ROOT) : "";
		String originalName = file.getOriginalFilename() != null ? file.getOriginalFilename() : "";
		String extension = "";
		int dotIdx = originalName.lastIndexOf('.');
		if (dotIdx >= 0) {
			extension = originalName.substring(dotIdx).toLowerCase(Locale.ROOT);
		}
		if (!ALLOWED_CONTENT_TYPES.contains(contentType) || !ALLOWED_EXTENSIONS.contains(extension)) {
			throw new UnsupportedMediaTypeException(
				"Unsupported delivery evidence format. Allowed types: JPEG, PNG, PDF."
			);
		}

		try (InputStream is = file.getInputStream()) {
			byte[] header = new byte[8];
			int read = is.read(header);
			if (!matchesAllowedMagicBytes(header, read, extension)) {
				throw new UnsupportedMediaTypeException(
					"File content does not match permitted JPEG, PNG, or PDF formats."
				);
			}
		} catch (IOException ex) {
			throw new BadRequestException("Unable to read uploaded evidence file.");
		}

		String safeExtension = ".jpg".equals(extension) ? ".jpg" : extension;
		String storedFileName = "evidence-" + UUID.randomUUID() + safeExtension;
		try {
			Path root = Paths.get(storageDir).toAbsolutePath().normalize();
			Files.createDirectories(root);
			Path destination = root.resolve(storedFileName).normalize();
			if (!destination.startsWith(root)) {
				throw new BadRequestException("Invalid file storage destination.");
			}
			try (InputStream in = file.getInputStream()) {
				Files.copy(in, destination);
			}
			return new StoredFileMeta(storedFileName, "image/jpg".equals(contentType) ? "image/jpeg" : contentType);
		} catch (IOException ex) {
			throw new IllegalStateException("Failed to store delivery evidence file safely.", ex);
		}
	}

	private boolean matchesAllowedMagicBytes(byte[] header, int len, String extension) {
		if (len < 4) {
			return false;
		}
		boolean isJpeg = (header[0] & 0xFF) == 0xFF && (header[1] & 0xFF) == 0xD8 && (header[2] & 0xFF) == 0xFF;
		boolean isPng = (header[0] & 0xFF) == 0x89 && header[1] == 'P' && header[2] == 'N' && header[3] == 'G';
		boolean isPdf = header[0] == '%' && header[1] == 'P' && header[2] == 'D' && header[3] == 'F';
		if (".jpg".equals(extension) || ".jpeg".equals(extension)) {
			return isJpeg;
		}
		if (".png".equals(extension)) {
			return isPng;
		}
		if (".pdf".equals(extension)) {
			return isPdf;
		}
		return false;
	}

	private boolean hasAdequateEvidence(DeliveryProof proof) {
		if (proof == null) {
			return false;
		}
		return proof.getSubmittedAt() != null
			|| proof.getProofUrl() != null
			|| proof.getEvidenceFileName() != null
			|| proof.getAcknowledgementNotes() != null
			|| proof.getReviewRequestReason() != null
			|| (proof.getRemarks() != null && !proof.getRemarks().isBlank());
	}

	private DeliveryDetailsDTO buildDeliveryDetailsDTO(DispatchTask task, boolean volunteerView) {
		Allocation allocation = task.getAllocation();
		AidNeed need = allocation.getNeed();
		ResourceOffer offer = allocation.getOffer();
		PartnerOrganization partner = offer.getPartner();
		User volunteer = task.getVolunteer();
		DeliveryProof proof = task.getDeliveryProof();
		LocalDateTime now = LocalDateTime.now();

		QuantitySummaryDTO needSummary = quantityAccountingService.getNeedQuantitySummary(need);
		FulfilmentSummaryDTO fulfilment = new FulfilmentSummaryDTO(
			needSummary.getTotalQuantity(),
			needSummary.getActiveReservedQuantity(),
			needSummary.getVerifiedDeliveredQuantity(),
			needSummary.getRemainingUnfulfilledQuantity(),
			needSummary.getRemainingAllocatableQuantity(),
			need.getStatus()
		);

		LocalDateTime deadline = DispatchSupport.effectiveDeliveryDeadline(task);
		boolean lateDelivery = task.getDeliveredAt() != null && deadline != null && task.getDeliveredAt().isAfter(deadline);

		DeliveryDetailsDTO dto = new DeliveryDetailsDTO();
		dto.setDispatchId(task.getId());
		dto.setDispatchStatus(task.getStatus());
		dto.setOverdue(DispatchSupport.isOverdue(task, now));
		dto.setLateDelivery(lateDelivery);

		dto.setAllocationId(allocation.getId());
		dto.setAllocationStatus(allocation.getStatus());
		dto.setAllocatedQty(allocation.getAllocatedQty());
		dto.setReportedDeliveredQty(task.getReportedDeliveredQty());
		dto.setUnit(need.getUnit());

		dto.setNeedId(need.getId());
		dto.setNeedCategory(need.getCategory());
		dto.setNeedUrgency(need.getUrgency());
		dto.setDeliveryArea(need.getArea());
		dto.setNeedValidUntil(need.getValidUntil());
		dto.setNeedStatus(need.getStatus());
		dto.setNeedFulfilment(fulfilment);

		dto.setOfferId(offer.getId());
		dto.setResourceName(offer.getResourceName());
		dto.setPickupArea(offer.getArea());
		dto.setOfferStatus(offer.getStatus());

		dto.setPartnerId(partner != null ? partner.getId() : null);
		dto.setPartnerName(partner != null ? partner.getName() : null);

		dto.setVolunteerId(volunteer != null ? volunteer.getId() : null);
		dto.setVolunteerName(volunteer != null ? volunteer.getName() : null);
		dto.setVolunteerEmail(volunteer != null ? volunteer.getEmail() : null);

		dto.setPlannedPickupAt(task.getPlannedPickupAt());
		dto.setPlannedDeliveryAt(deadline);
		dto.setPickedUpAt(task.getPickedUpAt());
		dto.setPickupRemarks(task.getPickupRemarks());
		dto.setDeliveredAt(task.getDeliveredAt());
		dto.setDeliveryRemarks(task.getDeliveryRemarks());

		dto.setHasDiscrepancy(task.isHasDiscrepancy());
		dto.setDiscrepancyResolved(task.isDiscrepancyResolved());
		dto.setDiscrepancyType(task.getDiscrepancyType());
		dto.setDiscrepancyActualQty(task.getDiscrepancyActualQty());
		dto.setDiscrepancyRemarks(task.getDiscrepancyRemarks());
		dto.setDiscrepancyReportedAt(task.getDiscrepancyReportedAt());

		if (proof != null) {
			dto.setVerificationStatus(proof.getVerificationStatus());
			dto.setVerificationMethod(proof.getVerificationMethod());
			dto.setHasEvidence(hasAdequateEvidence(proof));
			dto.setProofUrl(proof.getProofUrl());
			dto.setEvidenceFileName(proof.getEvidenceFileName());
			dto.setEvidenceContentType(proof.getEvidenceContentType());
			dto.setProofRemarks(proof.getRemarks());
			dto.setAcknowledgementNotes(proof.getAcknowledgementNotes());
			dto.setReviewRequestReason(proof.getReviewRequestReason());
			dto.setSubmittedByName(proof.getSubmittedBy() != null ? proof.getSubmittedBy().getName() : null);
			dto.setSubmittedAt(proof.getSubmittedAt());

			if (!volunteerView) {
				dto.setAcknowledgementIssuedAt(proof.getAcknowledgementIssuedAt());
				dto.setAcknowledgementExpiresAt(proof.getAcknowledgementExpiresAt());
			}
			dto.setAcknowledgementUsedAt(proof.getAcknowledgementUsedAt());
			dto.setAcknowledgementAttemptCount(proof.getAcknowledgementAttemptCount());
			dto.setAcknowledgementGenerationCount(proof.getAcknowledgementGenerationCount());
			dto.setHasActiveAcknowledgementCode(
				proof.getAcknowledgementCodeHash() != null
				&& proof.getAcknowledgementUsedAt() == null
				&& proof.getAcknowledgementExpiresAt() != null
				&& proof.getAcknowledgementExpiresAt().isAfter(now)
			);

			dto.setReviewedByName(proof.getReviewedBy() != null ? proof.getReviewedBy().getName() : null);
			dto.setReviewedAt(proof.getReviewedAt());
			dto.setRejectionReason(proof.getRejectionReason());
			dto.setReviewRemarks(proof.getReviewRemarks());
			dto.setConfirmedByName(proof.getConfirmedBy() != null ? proof.getConfirmedBy().getName() : null);
			dto.setConfirmedAt(proof.getConfirmedAt());
		} else {
			dto.setVerificationStatus(DeliveryVerificationStatus.PENDING);
			dto.setHasEvidence(false);
		}

		List<AuditEventDTO> history = auditService.getEntityHistory(DispatchSupport.ENTITY_TYPE_DISPATCH, task.getId());
		dto.setDispatchAuditHistory(history);
		return dto;
	}

	private ContributionDTO toContributionDTO(Allocation allocation) {
		ResourceOffer offer = allocation.getOffer();
		AidNeed need = allocation.getNeed();
		DispatchTask task = allocation.getDispatchTask();
		DeliveryProof proof = task != null ? task.getDeliveryProof() : null;

		return new ContributionDTO(
			allocation.getId(),
			offer.getId(),
			need.getId(),
			task != null ? task.getId() : null,
			offer.getResourceName(),
			need.getCategory(),
			allocation.getAllocatedQty(),
			need.getUnit(),
			need.getArea(),
			task != null ? task.getDeliveredAt() : null,
			proof != null ? proof.getConfirmedAt() : null,
			proof != null && proof.getVerificationMethod() != null ? proof.getVerificationMethod().name() : null
		);
	}

	private Specification<DispatchTask> buildDeliverySpecification(
			List<String> assignedAreaKeys,
			boolean pendingOnly,
			String search,
			DeliveryVerificationStatus verificationStatus,
			VerificationMethod verificationMethod,
			Long volunteerId,
			Long partnerId,
			String category,
			String area,
			LocalDateTime deliveredFrom,
			LocalDateTime deliveredTo,
			LocalDateTime verifiedFrom,
			LocalDateTime verifiedTo,
			Boolean hasDiscrepancy) {
		return (root, query, cb) -> {
			List<Predicate> predicates = new ArrayList<>();
			Join<DispatchTask, Allocation> allocJoin = root.join("allocation");
			Join<Allocation, AidNeed> needJoin = allocJoin.join("need");
			Join<Allocation, ResourceOffer> offerJoin = allocJoin.join("offer");
			Join<ResourceOffer, PartnerOrganization> partnerJoin = offerJoin.join("partner");
			Join<DispatchTask, User> volunteerJoin = root.join("volunteer", JoinType.LEFT);
			Join<DispatchTask, DeliveryProof> proofJoin = root.join("deliveryProof", JoinType.LEFT);

			predicates.add(cb.lower(cb.trim(needJoin.get("area"))).in(assignedAreaKeys));

			if (pendingOnly) {
				predicates.add(cb.or(
					cb.equal(root.get("status"), DispatchStatus.DELIVERED),
					cb.isTrue(root.get("hasDiscrepancy"))
				));
				predicates.add(cb.or(
					cb.isNull(proofJoin.get("verificationStatus")),
					cb.notEqual(proofJoin.get("verificationStatus"), DeliveryVerificationStatus.VERIFIED)
				));
			} else {
				predicates.add(root.get("status").in(List.of(DispatchStatus.DELIVERED, DispatchStatus.CONFIRMED)));
			}

			if (search != null && !search.isBlank()) {
				String trimmed = search.trim();
				String pattern = "%" + trimmed.toLowerCase(Locale.ROOT) + "%";
				List<Predicate> searchOr = new ArrayList<>();
				searchOr.add(cb.like(cb.lower(offerJoin.get("resourceName")), pattern));
				searchOr.add(cb.like(cb.lower(volunteerJoin.get("name")), pattern));
				searchOr.add(cb.like(cb.lower(partnerJoin.get("name")), pattern));
				searchOr.add(cb.like(cb.lower(needJoin.get("area")), pattern));
				try {
					Long parsed = Long.parseLong(trimmed);
					searchOr.add(cb.equal(root.get("id"), parsed));
					searchOr.add(cb.equal(allocJoin.get("id"), parsed));
				} catch (NumberFormatException ignored) {
				}
				predicates.add(cb.or(searchOr.toArray(new Predicate[0])));
			}

			if (verificationStatus != null) {
				if (verificationStatus == DeliveryVerificationStatus.PENDING) {
					predicates.add(cb.or(
						cb.isNull(proofJoin.get("verificationStatus")),
						cb.equal(proofJoin.get("verificationStatus"), DeliveryVerificationStatus.PENDING)
					));
				} else {
					predicates.add(cb.equal(proofJoin.get("verificationStatus"), verificationStatus));
				}
			}
			if (verificationMethod != null) {
				predicates.add(cb.equal(proofJoin.get("verificationMethod"), verificationMethod));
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
				predicates.add(cb.like(cb.lower(needJoin.get("area")), "%" + area.trim().toLowerCase(Locale.ROOT) + "%"));
			}
			if (deliveredFrom != null) {
				predicates.add(cb.greaterThanOrEqualTo(root.get("deliveredAt"), deliveredFrom));
			}
			if (deliveredTo != null) {
				predicates.add(cb.lessThanOrEqualTo(root.get("deliveredAt"), deliveredTo));
			}
			if (verifiedFrom != null) {
				predicates.add(cb.greaterThanOrEqualTo(proofJoin.get("confirmedAt"), verifiedFrom));
			}
			if (verifiedTo != null) {
				predicates.add(cb.lessThanOrEqualTo(proofJoin.get("confirmedAt"), verifiedTo));
			}
			if (hasDiscrepancy != null) {
				predicates.add(cb.equal(root.get("hasDiscrepancy"), hasDiscrepancy));
			}

			return cb.and(predicates.toArray(new Predicate[0]));
		};
	}

	private Specification<Allocation> buildContributionSpecification(
			Long partnerId,
			String search,
			String category,
			Long offerId,
			String area,
			LocalDateTime from,
			LocalDateTime to) {
		return (root, query, cb) -> {
			List<Predicate> predicates = new ArrayList<>();
			Join<Allocation, AidNeed> needJoin = root.join("need");
			Join<Allocation, ResourceOffer> offerJoin = root.join("offer");
			Join<ResourceOffer, PartnerOrganization> partnerJoin = offerJoin.join("partner");
			Join<Allocation, DispatchTask> dispatchJoin = root.join("dispatchTask");
			Join<DispatchTask, DeliveryProof> proofJoin = dispatchJoin.join("deliveryProof");

			predicates.add(cb.equal(partnerJoin.get("id"), partnerId));
			predicates.add(cb.equal(root.get("status"), AllocationStatus.FULFILLED));
			predicates.add(cb.isNotNull(proofJoin.get("confirmedAt")));

			if (search != null && !search.isBlank()) {
				String trimmed = search.trim();
				String pattern = "%" + trimmed.toLowerCase(Locale.ROOT) + "%";
				List<Predicate> searchOr = new ArrayList<>();
				searchOr.add(cb.like(cb.lower(offerJoin.get("resourceName")), pattern));
				searchOr.add(cb.like(cb.lower(needJoin.get("area")), pattern));
				try {
					Long parsed = Long.parseLong(trimmed);
					searchOr.add(cb.equal(root.get("id"), parsed));
					searchOr.add(cb.equal(offerJoin.get("id"), parsed));
				} catch (NumberFormatException ignored) {
				}
				predicates.add(cb.or(searchOr.toArray(new Predicate[0])));
			}
			if (category != null) {
				predicates.add(cb.equal(needJoin.get("category"), category));
			}
			if (offerId != null) {
				predicates.add(cb.equal(offerJoin.get("id"), offerId));
			}
			if (area != null && !area.isBlank()) {
				predicates.add(cb.like(cb.lower(needJoin.get("area")), "%" + area.trim().toLowerCase(Locale.ROOT) + "%"));
			}
			if (from != null) {
				predicates.add(cb.greaterThanOrEqualTo(proofJoin.get("confirmedAt"), from));
			}
			if (to != null) {
				predicates.add(cb.lessThanOrEqualTo(proofJoin.get("confirmedAt"), to));
			}

			return cb.and(predicates.toArray(new Predicate[0]));
		};
	}

	private User loadUser(String email, Role expectedRole, String deniedMessage) {
		User user = userRepo.findByEmail(DispatchSupport.normalizeEmail(email))
			.orElseThrow(() -> new ResourceNotFoundException("Authenticated user not found."));
		if (user.getRole() != expectedRole) {
			throw new AccessDeniedException(deniedMessage);
		}
		return user;
	}

	private String normalizeOptional(String val) {
		return val != null && !val.isBlank() ? val.trim() : null;
	}

	private void validatePagination(int page, int size, LocalDateTime from, LocalDateTime to) {
		if (page < 0) {
			throw new BadRequestException("Page index must be 0 or greater.");
		}
		if (size < 1 || size > MAX_PAGE_SIZE) {
			throw new BadRequestException("Page size must be between 1 and " + MAX_PAGE_SIZE + ".");
		}
		validateDates(from, to);
	}

	private void validateDates(LocalDateTime from, LocalDateTime to) {
		if (from != null && to != null && from.isAfter(to)) {
			throw new BadRequestException("Start date 'from' cannot be after 'to'.");
		}
	}

	private Sort parseDeliverySort(String rawSort, boolean pendingOnly) {
		if (rawSort == null || rawSort.isBlank()) {
			return Sort.by(pendingOnly ? Sort.Direction.ASC : Sort.Direction.DESC, "deliveredAt");
		}
		String[] parts = rawSort.split(",");
		String field = parts[0].trim();
		if (!ALLOWED_DELIVERY_SORTS.contains(field)) {
			throw new BadRequestException("Invalid sort field '" + field + "'.");
		}
		Sort.Direction dir = pendingOnly ? Sort.Direction.ASC : Sort.Direction.DESC;
		if (parts.length > 1 && !parts[1].isBlank()) {
			dir = "ASC".equalsIgnoreCase(parts[1].trim()) ? Sort.Direction.ASC : Sort.Direction.DESC;
		}
		return Sort.by(dir, field);
	}

	private Sort parseContributionSort(String rawSort) {
		if (rawSort == null || rawSort.isBlank()) {
			return Sort.by(Sort.Direction.DESC, "dispatchTask.deliveryProof.confirmedAt");
		}
		String[] parts = rawSort.split(",");
		String field = parts[0].trim();
		if (!ALLOWED_CONTRIBUTION_SORTS.contains(field)) {
			throw new BadRequestException("Invalid sort field '" + field + "'.");
		}
		String mapped = switch (field) {
			case "confirmedAt" -> "dispatchTask.deliveryProof.confirmedAt";
			case "deliveredAt" -> "dispatchTask.deliveredAt";
			default -> "allocatedQty";
		};
		Sort.Direction dir = parts.length > 1 && "ASC".equalsIgnoreCase(parts[1].trim())
			? Sort.Direction.ASC
			: Sort.Direction.DESC;
		return Sort.by(dir, mapped);
	}

	private record StoredFileMeta(String storedFileName, String contentType) {
	}
}
