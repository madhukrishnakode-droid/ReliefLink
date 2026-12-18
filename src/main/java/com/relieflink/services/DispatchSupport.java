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

		return new DispatchResponse(
			task.getId(),
			allocation.getId(),
			need.getId(),
			offer.getId(),
			volunteer != null ? volunteer.getId() : null,
			volunteer != null ? volunteer.getName() : null,
			offer.getResourceName(),
			need.getCategory(),
			allocation.getAllocatedQty(),
			need.getUnit(),
			partner != null ? partner.getId() : null,
			partner != null ? partner.getName() : null,
			offer.getArea(),
			need.getArea(),
			need.getUrgency(),
			task.getPlannedPickupAt(),
			effectiveDeliveryDeadline(task),
			task.getStatus(),
			isOverdue(task, now),
			task.getAssignedAt(),
			task.getAcceptedAt(),
			task.getCreatedAt(),
			task.getUpdatedAt()
		);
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

		return new DispatchDetailsDTO(
			task.getId(),
			task.getStatus(),
			isOverdue(task, now),
			task.getRemarks(),
			allocation.getId(),
			allocation.getStatus(),
			allocation.getAllocatedQty(),
			need.getUnit(),
			need.getId(),
			need.getCategory(),
			need.getUrgency(),
			need.getArea(),
			need.getHouseholdSizeBand(),
			need.getValidUntil(),
			need.getStatus(),
			offer.getId(),
			offer.getResourceName(),
			offer.getCategory(),
			offer.getArea(),
			offer.getAvailableFrom(),
			offer.getAvailableUntil(),
			offer.getStatus(),
			partner != null ? partner.getId() : null,
			partner != null ? partner.getName() : null,
			partner != null ? partner.getVerificationStatus() : null,
			partner != null ? partner.getContactPerson() : null,
			partner != null ? partner.getContactNumber() : null,
			volunteer != null ? volunteer.getId() : null,
			volunteer != null ? volunteer.getName() : null,
			volunteer != null ? volunteer.getEmail() : null,
			volunteerView || assignedBy == null ? null : assignedBy.getId(),
			assignedBy != null ? assignedBy.getName() : null,
			volunteerView || assignedBy == null ? null : assignedBy.getEmail(),
			task.getAssignedAt(),
			task.getPlannedPickupAt(),
			effectiveDeliveryDeadline(task),
			task.getAcceptedAt(),
			task.getDeclinedAt(),
			task.getDeclineReason(),
			task.getPickedUpAt(),
			task.getDeliveredAt(),
			volunteerView || cancelledBy == null ? null : cancelledBy.getId(),
			cancelledBy != null ? cancelledBy.getName() : null,
			task.getCancelledAt(),
			task.getCancellationReason(),
			task.getCreatedAt(),
			task.getUpdatedAt(),
			history
		);
	}
}
