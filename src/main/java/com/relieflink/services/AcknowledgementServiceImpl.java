package com.relieflink.services;

import java.security.SecureRandom;
import java.time.LocalDateTime;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import com.relieflink.dto.AcknowledgementCodeRequest;
import com.relieflink.dto.AcknowledgementCodeResponse;
import com.relieflink.dto.DeliveryDetailsDTO;
import com.relieflink.exceptions.BadRequestException;
import com.relieflink.exceptions.ConflictException;
import com.relieflink.exceptions.ResourceNotFoundException;
import com.relieflink.exceptions.TooManyRequestsException;
import com.relieflink.models.AidNeed;
import com.relieflink.models.Allocation;
import com.relieflink.models.AllocationStatus;
import com.relieflink.models.CoordinatorAreaSupport;
import com.relieflink.models.DeliveryProof;
import com.relieflink.models.DeliveryVerificationStatus;
import com.relieflink.models.DispatchStatus;
import com.relieflink.models.DispatchTask;
import com.relieflink.models.ResourceOffer;
import com.relieflink.models.Role;
import com.relieflink.models.User;
import com.relieflink.models.VerificationMethod;
import com.relieflink.repos.AidNeedRepo;
import com.relieflink.repos.AllocationRepo;
import com.relieflink.repos.DeliveryProofRepo;
import com.relieflink.repos.DispatchTaskRepo;
import com.relieflink.repos.ResourceOfferRepo;
import com.relieflink.repos.UserRepo;

@Service
public class AcknowledgementServiceImpl implements AcknowledgementService {

	private static final SecureRandom SECURE_RANDOM = new SecureRandom();

	@Value("${app.acknowledgement.validity-hours:24}")
	private long validityHours;

	@Value("${app.acknowledgement.max-attempts:5}")
	private int maxAttempts;

	@Value("${app.acknowledgement.generation-cooldown-seconds:30}")
	private long generationCooldownSeconds;

	@Value("${app.acknowledgement.max-generations-per-task:5}")
	private int maxGenerationsPerTask;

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
	private PasswordEncoder passwordEncoder;

	@Autowired
	private FulfilmentService fulfilmentService;

	@Autowired
	private DeliveryProofService deliveryProofService;

	@Autowired
	private AuditService auditService;

	@Override
	@Transactional(isolation = Isolation.READ_COMMITTED)
	public AcknowledgementCodeResponse generateAcknowledgementCode(Long dispatchId, String coordinatorEmail) {
		User coordinator = loadUser(coordinatorEmail, Role.COORDINATOR, "Only coordinators can generate acknowledgement codes.");

		DispatchTask taskRef = dispatchTaskRepo.findDetailsById(dispatchId)
			.orElseThrow(() -> new ResourceNotFoundException("Dispatch task not found with id: " + dispatchId));

		AidNeed need = aidNeedRepo.findByIdForUpdate(taskRef.getAllocation().getNeed().getId())
			.orElseThrow(() -> new ResourceNotFoundException("Community need not found."));
		CoordinatorAreaSupport.requireAreaAccess(
			coordinator,
			need.getArea(),
			"generate delivery acknowledgement codes"
		);
		resourceOfferRepo.findByIdForUpdate(taskRef.getAllocation().getOffer().getId())
			.orElseThrow(() -> new ResourceNotFoundException("Resource offer not found."));
		Allocation allocation = allocationRepo.findByIdForUpdate(taskRef.getAllocation().getId())
			.orElseThrow(() -> new ResourceNotFoundException("Allocation not found."));
		DispatchTask task = dispatchTaskRepo.findByIdForUpdate(dispatchId)
			.orElseThrow(() -> new ResourceNotFoundException("Dispatch task not found with id: " + dispatchId));

		if (task.getStatus() == DispatchStatus.CANCELLED
				|| task.getStatus() == DispatchStatus.DECLINED
				|| task.getStatus() == DispatchStatus.CONFIRMED) {
			throw new ConflictException(
				"Acknowledgement code cannot be generated for a dispatch task in status " + task.getStatus().name() + "."
			);
		}
		if (allocation.getStatus() == AllocationStatus.CANCELLED
				|| allocation.getStatus() == AllocationStatus.FULFILLED) {
			throw new ConflictException(
				"Acknowledgement code cannot be generated for an allocation in status " + allocation.getStatus().name() + "."
			);
		}

		DeliveryProof proof = deliveryProofRepo.findByDispatchIdForUpdate(dispatchId)
			.orElseGet(() -> {
				DeliveryProof created = new DeliveryProof();
				created.setDispatch(task);
				created.setVerificationStatus(DeliveryVerificationStatus.PENDING);
				return created;
			});

		if (proof.getVerificationStatus() == DeliveryVerificationStatus.VERIFIED) {
			throw new ConflictException("Delivery verification has already been completed for Dispatch #" + dispatchId + ".");
		}

		LocalDateTime now = LocalDateTime.now();
		if (proof.getAcknowledgementGenerationCount() >= maxGenerationsPerTask) {
			throw new TooManyRequestsException(
				"Acknowledgement code generation limit (" + maxGenerationsPerTask
				+ ") reached for Dispatch #" + dispatchId + "."
			);
		}
		if (proof.getAcknowledgementIssuedAt() != null
				&& generationCooldownSeconds > 0
				&& proof.getAcknowledgementIssuedAt().plusSeconds(generationCooldownSeconds).isAfter(now)) {
			throw new TooManyRequestsException(
				"Acknowledgement code was recently generated. Wait before regenerating."
			);
		}

		boolean isRegeneration = proof.getAcknowledgementGenerationCount() > 0;
		String plaintextCode = String.format("%06d", SECURE_RANDOM.nextInt(1_000_000));
		LocalDateTime expiresAt = now.plusHours(validityHours);

		proof.setAcknowledgementCodeHash(passwordEncoder.encode(plaintextCode));
		proof.setAcknowledgementIssuedAt(now);
		proof.setAcknowledgementExpiresAt(expiresAt);
		proof.setAcknowledgementUsedAt(null);
		proof.setAcknowledgementAttemptCount(0);
		proof.setAcknowledgementGenerationCount(proof.getAcknowledgementGenerationCount() + 1);
		deliveryProofRepo.saveAndFlush(proof);

		String action = isRegeneration ? "ACKNOWLEDGEMENT_CODE_REGENERATED" : "ACKNOWLEDGEMENT_CODE_GENERATED";
		String description = isRegeneration
			? "Regenerated single-use acknowledgement code (#" + proof.getAcknowledgementGenerationCount()
				+ ") for Dispatch #" + dispatchId + " (expires " + expiresAt + "); previous code invalidated."
			: "Generated single-use acknowledgement code for Dispatch #" + dispatchId + " (expires " + expiresAt + ").";

		auditService.recordEvent(
			coordinator,
			DispatchSupport.ENTITY_TYPE_DISPATCH,
			dispatchId,
			action,
			description
		);

		return new AcknowledgementCodeResponse(
			dispatchId,
			plaintextCode,
			now,
			expiresAt,
			proof.getAcknowledgementGenerationCount(),
			maxGenerationsPerTask
		);
	}

	@Override
	@Transactional(
		isolation = Isolation.READ_COMMITTED,
		noRollbackFor = { BadRequestException.class, TooManyRequestsException.class }
	)
	public DeliveryDetailsDTO submitAcknowledgementCode(
			Long dispatchId,
			String volunteerEmail,
			AcknowledgementCodeRequest request) {
		User volunteer = loadUser(volunteerEmail, Role.VOLUNTEER, "Only assigned volunteers can submit acknowledgement codes.");

		if (request == null || request.getAcknowledgementCode() == null || !request.getAcknowledgementCode().trim().matches("^\\d{6}$")) {
			throw new BadRequestException("A valid 6-digit numeric acknowledgement code is required.");
		}
		String submittedCode = request.getAcknowledgementCode().trim();

		DispatchTask taskRef = dispatchTaskRepo.findDetailsById(dispatchId)
			.orElseThrow(() -> new ResourceNotFoundException("Dispatch task not found with id: " + dispatchId));

		AidNeed need = aidNeedRepo.findByIdForUpdate(taskRef.getAllocation().getNeed().getId())
			.orElseThrow(() -> new ResourceNotFoundException("Community need not found."));
		ResourceOffer offer = resourceOfferRepo.findByIdForUpdate(taskRef.getAllocation().getOffer().getId())
			.orElseThrow(() -> new ResourceNotFoundException("Resource offer not found."));
		Allocation allocation = allocationRepo.findByIdForUpdate(taskRef.getAllocation().getId())
			.orElseThrow(() -> new ResourceNotFoundException("Allocation not found."));
		DispatchTask task = dispatchTaskRepo.findByIdForUpdate(dispatchId)
			.orElseThrow(() -> new ResourceNotFoundException("Dispatch task not found with id: " + dispatchId));

		if (task.getVolunteer() == null || !task.getVolunteer().getId().equals(volunteer.getId())) {
			throw new AccessDeniedException("You are not assigned to dispatch task #" + dispatchId + ".");
		}
		if (task.getStatus() == DispatchStatus.CONFIRMED) {
			throw new ConflictException("Dispatch task #" + dispatchId + " has already been confirmed.");
		}
		if (task.getStatus() != DispatchStatus.DELIVERED) {
			throw new ConflictException(
				"Acknowledgement code can only be submitted after delivery is reported (DELIVERED). Current status: "
				+ task.getStatus().name() + "."
			);
		}
		if (allocation.getStatus() != AllocationStatus.DISPATCHED) {
			throw new ConflictException(
				"Underlying allocation #" + allocation.getId() + " is not active (status: " + allocation.getStatus().name() + ")."
			);
		}
		if (task.isHasDiscrepancy() && !task.isDiscrepancyResolved()) {
			throw new ConflictException(
				"Dispatch task #" + dispatchId + " has an unresolved delivery discrepancy and requires coordinator resolution."
			);
		}

		DeliveryProof proof = deliveryProofRepo.findByDispatchIdForUpdate(dispatchId)
			.orElseThrow(() -> new ConflictException("No acknowledgement code has been issued for Dispatch #" + dispatchId + "."));

		if (proof.getVerificationStatus() == DeliveryVerificationStatus.VERIFIED) {
			throw new ConflictException("Dispatch #" + dispatchId + " delivery is already verified.");
		}
		if (proof.getAcknowledgementUsedAt() != null) {
			throw new ConflictException("Acknowledgement code has already been used.");
		}
		if (proof.getAcknowledgementCodeHash() == null || proof.getAcknowledgementCodeHash().isBlank()) {
			throw new ConflictException("No active acknowledgement code is available for Dispatch #" + dispatchId + ".");
		}
		if (proof.getAcknowledgementAttemptCount() >= maxAttempts) {
			throw new TooManyRequestsException(
				"Maximum failed acknowledgement attempts (" + maxAttempts
				+ ") reached. Request coordinator review instead."
			);
		}

		LocalDateTime now = LocalDateTime.now();
		if (proof.getAcknowledgementExpiresAt() == null || proof.getAcknowledgementExpiresAt().isBefore(now)) {
			throw new ConflictException("Acknowledgement code has expired. Request a new code or coordinator review.");
		}

		if (!passwordEncoder.matches(submittedCode, proof.getAcknowledgementCodeHash())) {
			int updatedAttempts = proof.getAcknowledgementAttemptCount() + 1;
			proof.setAcknowledgementAttemptCount(updatedAttempts);
			deliveryProofRepo.saveAndFlush(proof);

			auditService.recordEvent(
				volunteer,
				DispatchSupport.ENTITY_TYPE_DISPATCH,
				dispatchId,
				"ACKNOWLEDGEMENT_FAILED_ATTEMPT",
				"Failed acknowledgement code verification attempt #" + updatedAttempts
					+ " for Dispatch #" + dispatchId + "."
			);

			if (updatedAttempts >= maxAttempts) {
				throw new TooManyRequestsException(
					"Invalid acknowledgement code. Maximum attempt limit (" + maxAttempts
					+ ") reached; request coordinator review."
				);
			}
			throw new BadRequestException(
				"Invalid acknowledgement code. Attempt " + updatedAttempts + " of " + maxAttempts + "."
			);
		}

		proof.setAcknowledgementUsedAt(now);
		proof.setSubmittedBy(volunteer);
		if (proof.getSubmittedAt() == null) {
			proof.setSubmittedAt(now);
		}

		fulfilmentService.confirmVerifiedFulfilment(
			task,
			proof,
			allocation,
			need,
			offer,
			volunteer,
			VerificationMethod.ACKNOWLEDGEMENT_CODE,
			null,
			now
		);

		auditService.recordEvent(
			volunteer,
			DispatchSupport.ENTITY_TYPE_DISPATCH,
			dispatchId,
			"ACKNOWLEDGEMENT_VERIFIED",
			"Volunteer #" + volunteer.getId() + " (" + volunteer.getName()
				+ ") submitted valid recipient acknowledgement code for Dispatch #" + dispatchId + "."
		);

		return deliveryProofService.getCoordinatorDeliveryDetails(dispatchId);
	}

	private User loadUser(String email, Role expectedRole, String deniedMessage) {
		User user = userRepo.findByEmail(DispatchSupport.normalizeEmail(email))
			.orElseThrow(() -> new ResourceNotFoundException("Authenticated user not found."));
		if (user.getRole() != expectedRole) {
			throw new AccessDeniedException(deniedMessage);
		}
		return user;
	}
}
