package com.relieflink.services;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;

import com.relieflink.dto.AuditEventDTO;
import com.relieflink.dto.DispatchDetailsDTO;
import com.relieflink.dto.DispatchResponse;
import com.relieflink.exceptions.BadRequestException;
import com.relieflink.exceptions.ConflictException;
import com.relieflink.models.AidNeed;
import com.relieflink.models.Allocation;
import com.relieflink.models.AllocationStatus;
import com.relieflink.models.DispatchStatus;
import com.relieflink.models.DispatchTask;
import com.relieflink.models.NeedStatus;
import com.relieflink.models.OfferStatus;
import com.relieflink.models.PartnerOrganization;
import com.relieflink.models.ResourceOffer;
import com.relieflink.models.User;
import com.relieflink.models.VerificationStatus;

final class DispatchSupport {

	static final String ENTITY_TYPE_DISPATCH = "DispatchTask";

	static final List<DispatchStatus> ACTIVE_DISPATCH_STATUSES = List.of(
		DispatchStatus.ASSIGNED,
		DispatchStatus.ACCEPTED,
		DispatchStatus.PICKED_UP
	);

	static final List<DispatchStatus> MODIFIABLE_BEFORE_PICKUP_STATUSES = List.of(
		DispatchStatus.ASSIGNED,
		DispatchStatus.ACCEPTED,
		DispatchStatus.DECLINED
	);

	private DispatchSupport() {
	}

	static LocalDateTime effectiveDeliveryDeadline(DispatchTask task) {
		if (task == null) {
			return null;
		}
		return task.getPlannedDeliveryAt() != null ? task.getPlannedDeliveryAt() : task.getPlannedAt();
	}

	static boolean isOverdue(DispatchTask task, LocalDateTime now) {
		if (task == null) {
			return false;
		}
		DispatchStatus status = task.getStatus();
		if (status == null || !ACTIVE_DISPATCH_STATUSES.contains(status)) {
			return false;
		}
		LocalDateTime deadline = effectiveDeliveryDeadline(task);
		return deadline != null && deadline.isBefore(now);
	}

	static void validateAllocationForDispatchOrReplan(
			Allocation allocation,
			boolean expectDispatchedForAlreadyActiveReassign,
			LocalDateTime now) {
		if (!expectDispatchedForAlreadyActiveReassign) {
			if (allocation.getStatus() != AllocationStatus.RESERVED) {
				throw new ConflictException(
					"Allocation #" + allocation.getId() + " is not eligible for dispatch. Status: "
					+ allocation.getStatus().name() + "."
				);
			}
		} else {
			if (allocation.getStatus() != AllocationStatus.RESERVED
					&& allocation.getStatus() != AllocationStatus.DISPATCHED) {
				throw new ConflictException(
					"Allocation #" + allocation.getId() + " is no longer active. Status: "
					+ allocation.getStatus().name() + "."
				);
			}
		}

		if (allocation.getAllocatedQty() == null || allocation.getAllocatedQty().compareTo(BigDecimal.ZERO) <= 0) {
			throw new ConflictException("Allocation #" + allocation.getId() + " has an invalid allocated quantity.");
		}

		ResourceOffer offer = allocation.getOffer();
		PartnerOrganization partner = offer.getPartner();
		AidNeed need = allocation.getNeed();

		if (partner == null || partner.getVerificationStatus() != VerificationStatus.VERIFIED) {
			throw new ConflictException(
				"Partner organization for Offer #" + offer.getId() + " is not VERIFIED."
			);
		}
		if (offer.getStatus() == OfferStatus.WITHDRAWN || offer.getStatus() == OfferStatus.EXPIRED) {
			throw new ConflictException(
				"Resource offer #" + offer.getId() + " cannot be dispatched because its status is "
				+ offer.getStatus().name() + "."
			);
		}
		if (offer.getAvailableUntil() == null || !offer.getAvailableUntil().isAfter(now)) {
			throw new ConflictException(
				"Resource offer #" + offer.getId() + " availability period has expired."
			);
		}
		if (need.getStatus() != NeedStatus.OPEN && need.getStatus() != NeedStatus.PARTIALLY_FULFILLED) {
			throw new ConflictException(
				"Community need #" + need.getId() + " is not active. Status: " + need.getStatus().name() + "."
			);
		}
		if (need.getValidUntil() == null || !need.getValidUntil().isAfter(now)) {
			throw new ConflictException(
				"Community need #" + need.getId() + " validity deadline has expired."
			);
		}
	}

	static void validateSchedule(
			LocalDateTime plannedPickupAt,
			LocalDateTime plannedDeliveryAt,
			ResourceOffer offer,
			AidNeed need,
			LocalDateTime now) {
		if (plannedPickupAt == null) {
			throw new BadRequestException("Planned pickup date and time is required.");
		}
		if (plannedDeliveryAt == null) {
			throw new BadRequestException("Planned delivery date and time is required.");
		}
		if (plannedPickupAt.isBefore(now)) {
			throw new BadRequestException("Planned pickup date and time cannot be in the past.");
		}
		if (plannedDeliveryAt.isBefore(plannedPickupAt)) {
			throw new BadRequestException("Planned delivery time cannot be earlier than planned pickup time.");
		}
		if (offer.getAvailableFrom() != null && plannedPickupAt.isBefore(offer.getAvailableFrom())) {
			throw new ConflictException(
				"Planned pickup (" + plannedPickupAt + ") is before the resource offer's availability start ("
				+ offer.getAvailableFrom() + ")."
			);
		}
		if (offer.getAvailableUntil() != null && plannedPickupAt.isAfter(offer.getAvailableUntil())) {
			throw new ConflictException(
				"Planned pickup (" + plannedPickupAt + ") exceeds the resource offer's availability deadline ("
				+ offer.getAvailableUntil() + ")."
			);
		}
		if (need.getValidUntil() != null && plannedDeliveryAt.isAfter(need.getValidUntil())) {
			throw new ConflictException(
				"Planned delivery (" + plannedDeliveryAt + ") exceeds the community need's validity deadline ("
				+ need.getValidUntil() + ")."
			);
		}
	}

	static String normalizeEmail(String email) {
		return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
	}

	static DispatchResponse toResponse(DispatchTask task, LocalDateTime now) {
		Allocation allocation = task.getAllocation();
		AidNeed need = allocation.getNeed();
		ResourceOffer offer = allocation.getOffer();
		PartnerOrganization partner = offer.getPartner();
		User volunteer = task.getVolunteer();
		var proof = task.getDeliveryProof();

		DispatchResponse dto = new DispatchResponse();
		dto.setId(task.getId());
		dto.setAllocationId(allocation.getId());
		dto.setNeedId(need.getId());
		dto.setOfferId(offer.getId());
		dto.setVolunteerId(volunteer != null ? volunteer.getId() : null);
		dto.setVolunteerName(volunteer != null ? volunteer.getName() : null);
		dto.setResourceName(offer.getResourceName());
		dto.setCategory(need.getCategory());
		dto.setAllocatedQty(allocation.getAllocatedQty());
		dto.setUnit(need.getUnit());
		dto.setPartnerId(partner != null ? partner.getId() : null);
		dto.setPartnerName(partner != null ? partner.getName() : null);
		dto.setPickupArea(offer.getArea());
		dto.setPickupLatitude(offer.getPickupLatitude());
		dto.setPickupLongitude(offer.getPickupLongitude());
		dto.setDeliveryArea(need.getArea());
		dto.setDeliveryLatitude(need.getDeliveryLatitude());
		dto.setDeliveryLongitude(need.getDeliveryLongitude());
		dto.setNeedUrgency(need.getUrgency());
		dto.setPlannedPickupAt(task.getPlannedPickupAt());
		dto.setPlannedDeliveryAt(effectiveDeliveryDeadline(task));
		dto.setStatus(task.getStatus());
		dto.setOverdue(isOverdue(task, now));
		dto.setAssignedAt(task.getAssignedAt());
		dto.setAcceptedAt(task.getAcceptedAt());
		dto.setPickedUpAt(task.getPickedUpAt());
		dto.setDeliveredAt(task.getDeliveredAt());
		dto.setReportedDeliveredQty(task.getReportedDeliveredQty());
		dto.setVerificationStatus(proof != null ? proof.getVerificationStatus() : null);
		dto.setHasDiscrepancy(task.isHasDiscrepancy());
		dto.setConfirmedAt(proof != null ? proof.getConfirmedAt() : null);
		dto.setCreatedAt(task.getCreatedAt());
		dto.setUpdatedAt(task.getUpdatedAt());
		return dto;
	}

	static DispatchDetailsDTO toDetailsDTO(
			DispatchTask task,
			List<AuditEventDTO> history,
			boolean volunteerView,
			LocalDateTime now) {
		Allocation allocation = task.getAllocation();
		AidNeed need = allocation.getNeed();
		ResourceOffer offer = allocation.getOffer();
		PartnerOrganization partner = offer.getPartner();
		User volunteer = task.getVolunteer();
		User assignedBy = task.getAssignedBy();
		User cancelledBy = task.getCancelledBy();
		var proof = task.getDeliveryProof();

		DispatchDetailsDTO dto = new DispatchDetailsDTO();
		dto.setId(task.getId());
		dto.setStatus(task.getStatus());
		dto.setOverdue(isOverdue(task, now));
		dto.setRemarks(task.getRemarks());
		dto.setAllocationId(allocation.getId());
		dto.setAllocationStatus(allocation.getStatus());
		dto.setAllocatedQty(allocation.getAllocatedQty());
		dto.setUnit(need.getUnit());
		dto.setNeedId(need.getId());
		dto.setNeedCategory(need.getCategory());
		dto.setNeedUrgency(need.getUrgency());
		dto.setDeliveryArea(need.getArea());
		dto.setDeliveryLatitude(need.getDeliveryLatitude());
		dto.setDeliveryLongitude(need.getDeliveryLongitude());
		dto.setNeedHouseholdSizeBand(need.getHouseholdSizeBand());
		dto.setNeedValidUntil(need.getValidUntil());
		dto.setNeedStatus(need.getStatus());
		dto.setOfferId(offer.getId());
		dto.setResourceName(offer.getResourceName());
		dto.setOfferCategory(offer.getCategory());
		dto.setPickupArea(offer.getArea());
		dto.setPickupLatitude(offer.getPickupLatitude());
		dto.setPickupLongitude(offer.getPickupLongitude());
		dto.setOfferAvailableFrom(offer.getAvailableFrom());
		dto.setOfferAvailableUntil(offer.getAvailableUntil());
		dto.setOfferStatus(offer.getStatus());
		dto.setPartnerId(partner != null ? partner.getId() : null);
		dto.setPartnerName(partner != null ? partner.getName() : null);
		dto.setPartnerVerificationStatus(partner != null ? partner.getVerificationStatus() : null);
		dto.setPartnerContactPerson(partner != null ? partner.getContactPerson() : null);
		dto.setPartnerContactNumber(partner != null ? partner.getContactNumber() : null);
		dto.setVolunteerId(volunteer != null ? volunteer.getId() : null);
		dto.setVolunteerName(volunteer != null ? volunteer.getName() : null);
		dto.setVolunteerEmail(volunteer != null ? volunteer.getEmail() : null);
		dto.setAssignedById(volunteerView || assignedBy == null ? null : assignedBy.getId());
		dto.setAssignedByName(assignedBy != null ? assignedBy.getName() : null);
		dto.setAssignedByEmail(volunteerView || assignedBy == null ? null : assignedBy.getEmail());
		dto.setAssignedAt(task.getAssignedAt());
		dto.setPlannedPickupAt(task.getPlannedPickupAt());
		dto.setPlannedDeliveryAt(effectiveDeliveryDeadline(task));
		dto.setAcceptedAt(task.getAcceptedAt());
		dto.setDeclinedAt(task.getDeclinedAt());
		dto.setDeclineReason(task.getDeclineReason());
		dto.setPickedUpAt(task.getPickedUpAt());
		dto.setPickupRemarks(task.getPickupRemarks());
		dto.setDeliveredAt(task.getDeliveredAt());
		dto.setReportedDeliveredQty(task.getReportedDeliveredQty());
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
			dto.setHasActiveAcknowledgementCode(
				proof.getAcknowledgementCodeHash() != null
				&& proof.getAcknowledgementUsedAt() == null
				&& proof.getAcknowledgementExpiresAt() != null
				&& proof.getAcknowledgementExpiresAt().isAfter(now)
			);
			dto.setAcknowledgementIssuedAt(volunteerView ? null : proof.getAcknowledgementIssuedAt());
			dto.setAcknowledgementExpiresAt(volunteerView ? null : proof.getAcknowledgementExpiresAt());
			dto.setAcknowledgementUsedAt(proof.getAcknowledgementUsedAt());
			dto.setAcknowledgementAttemptCount(proof.getAcknowledgementAttemptCount());
			dto.setProofUrl(proof.getProofUrl());
			dto.setEvidenceFileName(proof.getEvidenceFileName());
			dto.setAcknowledgementNotes(proof.getAcknowledgementNotes());
			dto.setProofRemarks(proof.getRemarks());
			dto.setReviewRequestReason(proof.getReviewRequestReason());
			dto.setSubmittedByName(proof.getSubmittedBy() != null ? proof.getSubmittedBy().getName() : null);
			dto.setSubmittedAt(proof.getSubmittedAt());
			dto.setReviewedByName(proof.getReviewedBy() != null ? proof.getReviewedBy().getName() : null);
			dto.setReviewedAt(proof.getReviewedAt());
			dto.setRejectionReason(proof.getRejectionReason());
			dto.setReviewRemarks(proof.getReviewRemarks());
			dto.setConfirmedByName(proof.getConfirmedBy() != null ? proof.getConfirmedBy().getName() : null);
			dto.setConfirmedAt(proof.getConfirmedAt());
		}
		dto.setCancelledById(volunteerView || cancelledBy == null ? null : cancelledBy.getId());
		dto.setCancelledByName(cancelledBy != null ? cancelledBy.getName() : null);
		dto.setCancelledAt(task.getCancelledAt());
		dto.setCancellationReason(task.getCancellationReason());
		dto.setCreatedAt(task.getCreatedAt());
		dto.setUpdatedAt(task.getUpdatedAt());
		dto.setAuditHistory(history);
		return dto;
	}
}
