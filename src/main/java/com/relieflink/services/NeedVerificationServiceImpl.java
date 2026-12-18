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
import com.relieflink.dto.NeedCancellationRequest;
import com.relieflink.dto.NeedDetailsDTO;
import com.relieflink.dto.NeedRejectionRequest;
import com.relieflink.dto.NeedVerificationRequest;
import com.relieflink.dto.QuantitySummaryDTO;
import com.relieflink.exceptions.BadRequestException;
import com.relieflink.exceptions.ConflictException;
import com.relieflink.exceptions.ResourceNotFoundException;
import com.relieflink.models.AidNeed;
import com.relieflink.models.CoordinatorAreaSupport;
import com.relieflink.models.MeasurementUnit;
import com.relieflink.models.NeedStatus;
import com.relieflink.models.NotificationSeverity;
import com.relieflink.models.NotificationType;
import com.relieflink.models.Role;
import com.relieflink.models.User;
import com.relieflink.repos.AidNeedRepo;
import com.relieflink.repos.UserRepo;

@Service
public class NeedVerificationServiceImpl implements NeedVerificationService {

	@Autowired
	private AidNeedRepo aidNeedRepo;

	@Autowired
	private QuantityAccountingService quantityAccountingService;

	@Autowired
	private UserRepo userRepo;

	@Autowired
	private AuditService auditService;

	@Autowired
	private NotificationService notificationService;

	@Autowired
	private NotificationRecipientService recipientService;

	@Override
	@Transactional(isolation = Isolation.READ_COMMITTED)
	public NeedDetailsDTO verifyNeed(Long id, String coordinatorEmail, NeedVerificationRequest request) {
		User coordinator = loadCoordinator(coordinatorEmail);
		AidNeed need = aidNeedRepo.findByIdForUpdate(id)
			.orElseThrow(() -> new ResourceNotFoundException("Community need not found with id: " + id));
		CoordinatorAreaSupport.requireAreaAccess(coordinator, need.getArea(), "verify community needs");

		if (need.getStatus() != NeedStatus.PENDING) {
			throw new ConflictException(
				"Only PENDING needs can be verified. Current status: " + need.getStatus().name() + "."
			);
		}

		if (need.getValidUntil() == null || !need.getValidUntil().isAfter(LocalDateTime.now())) {
			throw new ConflictException("Expired community needs cannot be verified.");
		}

		validateRequiredNeedFields(need);

		String remarks = (request != null && request.getRemarks() != null && !request.getRemarks().isBlank())
			? request.getRemarks().trim()
			: null;

		need.setStatus(NeedStatus.OPEN);
		need.setVerifiedBy(coordinator);
		need.setVerifiedAt(LocalDateTime.now());
		need.setVerificationRemarks(remarks);

		AidNeed saved = aidNeedRepo.saveAndFlush(need);
		String desc = remarks != null
			? "Community need #" + saved.getId() + " verified (OPEN). Remarks: " + remarks
			: "Community need #" + saved.getId() + " verified (OPEN).";

		auditService.recordEvent(
			coordinator,
			NeedValidationSupport.ENTITY_TYPE_NEED,
			saved.getId(),
			"NEED_VERIFIED",
			desc
		);
		notificationService.notifyUsers(
			recipientService.getCoordinatorsForArea(saved.getArea()),
			NotificationType.NEED_VERIFIED,
			NotificationSeverity.SUCCESS,
			"Community need verified",
			"Need #" + saved.getId() + " (" + saved.getCategory() + ", " + saved.getArea() + ") is now OPEN for matching.",
			NeedValidationSupport.ENTITY_TYPE_NEED,
			saved.getId(),
			"NEED_VERIFIED:" + saved.getId()
		);

		return buildDetailsResponse(saved);
	}

	@Override
	@Transactional(isolation = Isolation.READ_COMMITTED)
	public NeedDetailsDTO rejectNeed(Long id, String coordinatorEmail, NeedRejectionRequest request) {
		User coordinator = loadCoordinator(coordinatorEmail);
		AidNeed need = aidNeedRepo.findByIdForUpdate(id)
			.orElseThrow(() -> new ResourceNotFoundException("Community need not found with id: " + id));
		CoordinatorAreaSupport.requireAreaAccess(coordinator, need.getArea(), "reject community needs");

		if (need.getStatus() != NeedStatus.PENDING) {
			throw new ConflictException(
				"Only PENDING needs can be rejected. Current status: " + need.getStatus().name() + "."
			);
		}

		if (request == null || request.getReason() == null || request.getReason().isBlank()) {
			throw new BadRequestException("Rejection reason is required.");
		}
		String reason = request.getReason().trim();

		need.setStatus(NeedStatus.REJECTED);
		need.setVerifiedBy(coordinator);
		need.setVerifiedAt(LocalDateTime.now());
		need.setVerificationRemarks(reason);

		AidNeed saved = aidNeedRepo.saveAndFlush(need);
		auditService.recordEvent(
			coordinator,
			NeedValidationSupport.ENTITY_TYPE_NEED,
			saved.getId(),
			"NEED_REJECTED",
			"Community need #" + saved.getId() + " rejected (REJECTED). Reason: " + reason
		);
		notificationService.notifyUsers(
			recipientService.getCoordinatorsForArea(saved.getArea()),
			NotificationType.NEED_REJECTED,
			NotificationSeverity.WARNING,
			"Community need rejected",
			"Need #" + saved.getId() + " (" + saved.getCategory() + ") was rejected. Reason: " + reason,
			NeedValidationSupport.ENTITY_TYPE_NEED,
			saved.getId(),
			"NEED_REJECTED:" + saved.getId()
		);

		return buildDetailsResponse(saved);
	}

	@Override
	@Transactional(isolation = Isolation.READ_COMMITTED)
	public NeedDetailsDTO cancelNeed(Long id, String coordinatorEmail, NeedCancellationRequest request) {
		User coordinator = loadCoordinator(coordinatorEmail);
		AidNeed need = aidNeedRepo.findByIdForUpdate(id)
			.orElseThrow(() -> new ResourceNotFoundException("Community need not found with id: " + id));
		CoordinatorAreaSupport.requireAreaAccess(coordinator, need.getArea(), "cancel community needs");

		if (request == null || request.getReason() == null || request.getReason().isBlank()) {
			throw new BadRequestException("Cancellation reason is required.");
		}
		String reason = request.getReason().trim();

		NeedStatus status = need.getStatus();
		if (status != NeedStatus.PENDING && status != NeedStatus.OPEN) {
			throw new ConflictException(
				"Needs in status " + status.name() + " cannot be cancelled."
			);
		}

		if (status == NeedStatus.OPEN
				&& quantityAccountingService.hasActiveNeedAllocations(need.getId())) {
			throw new ConflictException(
				"Cannot cancel an OPEN need that has active allocations or dispatch tasks."
			);
		}

		need.setStatus(NeedStatus.CANCELLED);
		need.setVerifiedBy(coordinator);
		need.setVerifiedAt(LocalDateTime.now());
		need.setVerificationRemarks(reason);

		AidNeed saved = aidNeedRepo.saveAndFlush(need);
		auditService.recordEvent(
			coordinator,
			NeedValidationSupport.ENTITY_TYPE_NEED,
			saved.getId(),
			"NEED_CANCELLED",
			"Community need #" + saved.getId() + " cancelled (CANCELLED). Reason: " + reason
		);

		return buildDetailsResponse(saved);
	}

	@Override
	@Transactional(readOnly = true)
	public boolean isEligibleForMatching(Long needId) {
		return aidNeedRepo.findById(needId)
			.map(this::isNeedEligible)
			.orElse(false);
	}

	@Override
	@Transactional(readOnly = true)
	public AidNeed requireEligibleNeed(Long needId) {
		AidNeed need = aidNeedRepo.findById(needId)
			.orElseThrow(() -> new ResourceNotFoundException("Community need not found with id: " + needId));

		if (need.getStatus() != NeedStatus.OPEN && need.getStatus() != NeedStatus.PARTIALLY_FULFILLED) {
			throw new ConflictException(
				"Need #" + needId + " is not eligible for matching. Current status: " + need.getStatus().name() + "."
			);
		}
		if (need.getValidUntil() == null || !need.getValidUntil().isAfter(LocalDateTime.now())) {
			throw new ConflictException("Need #" + needId + " has expired and cannot be matched.");
		}
		QuantitySummaryDTO summary = quantityAccountingService.getNeedQuantitySummary(need);
		if (summary.getRemainingAllocatableQuantity().compareTo(BigDecimal.ZERO) <= 0) {
			throw new ConflictException("Need #" + needId + " has no remaining quantity available for allocation.");
		}
		return need;
	}

	private boolean isNeedEligible(AidNeed need) {
		if (need.getStatus() != NeedStatus.OPEN && need.getStatus() != NeedStatus.PARTIALLY_FULFILLED) {
			return false;
		}
		if (need.getValidUntil() == null || !need.getValidUntil().isAfter(LocalDateTime.now())) {
			return false;
		}
		QuantitySummaryDTO summary = quantityAccountingService.getNeedQuantitySummary(need);
		return summary.getRemainingAllocatableQuantity().compareTo(BigDecimal.ZERO) > 0;
	}

	private void validateRequiredNeedFields(AidNeed need) {
		NeedValidationSupport.validateCategory(need.getCategory());
		MeasurementUnit unit = NeedValidationSupport.validateUnit(need.getUnit());
		NeedValidationSupport.validateQuantity(need.getQuantity(), unit);
		if (need.getUrgency() == null || need.getArea() == null || need.getArea().isBlank()) {
			throw new BadRequestException("Need is missing required resource or area details.");
		}
	}

	private NeedDetailsDTO buildDetailsResponse(AidNeed need) {
		QuantitySummaryDTO summary = quantityAccountingService.getNeedQuantitySummary(need);
		List<AuditEventDTO> history = auditService.getEntityHistory(NeedValidationSupport.ENTITY_TYPE_NEED, need.getId());
		return NeedValidationSupport.toNeedDetailsDTO(
			need,
			summary.getActiveReservedQuantity(),
			summary.getVerifiedDeliveredQuantity(),
			history
		);
	}

	private User loadCoordinator(String email) {
		String normalized = NeedValidationSupport.normalizeEmail(email);
		User user = userRepo.findByEmail(normalized)
			.orElseThrow(() -> new ResourceNotFoundException("Authenticated coordinator user not found."));
		if (user.getRole() != Role.COORDINATOR) {
			throw new AccessDeniedException("Only coordinators can perform verification or cancellation actions.");
		}
		return user;
	}
}
