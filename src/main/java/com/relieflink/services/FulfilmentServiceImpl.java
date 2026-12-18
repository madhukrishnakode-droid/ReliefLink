package com.relieflink.services;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.relieflink.dto.FulfilmentSummaryDTO;
import com.relieflink.dto.QuantitySummaryDTO;
import com.relieflink.exceptions.ConflictException;
import com.relieflink.models.AidNeed;
import com.relieflink.models.Allocation;
import com.relieflink.models.AllocationStatus;
import com.relieflink.models.DeliveryProof;
import com.relieflink.models.DeliveryVerificationStatus;
import com.relieflink.models.DispatchStatus;
import com.relieflink.models.DispatchTask;
import com.relieflink.models.NeedStatus;
import com.relieflink.models.ResourceOffer;
import com.relieflink.models.User;
import com.relieflink.models.VerificationMethod;
import com.relieflink.repos.AidNeedRepo;
import com.relieflink.repos.AllocationRepo;
import com.relieflink.repos.DeliveryProofRepo;
import com.relieflink.repos.DispatchTaskRepo;

@Service
public class FulfilmentServiceImpl implements FulfilmentService {

	@Autowired
	private DeliveryProofRepo deliveryProofRepo;

	@Autowired
	private DispatchTaskRepo dispatchTaskRepo;

	@Autowired
	private AllocationRepo allocationRepo;

	@Autowired
	private AidNeedRepo aidNeedRepo;

	@Autowired
	private QuantityAccountingService quantityAccountingService;

	@Autowired
	private AuditService auditService;

	@Override
	@Transactional
	public FulfilmentSummaryDTO confirmVerifiedFulfilment(
			DispatchTask task,
			DeliveryProof proof,
			Allocation allocation,
			AidNeed need,
			ResourceOffer offer,
			User actor,
			VerificationMethod verificationMethod,
			String reviewRemarks,
			LocalDateTime confirmedAt) {
		if (task.getStatus() != DispatchStatus.DELIVERED) {
			throw new ConflictException(
				"Only DELIVERED dispatch tasks can be confirmed. Current status: " + task.getStatus().name() + "."
			);
		}
		if (allocation.getStatus() == AllocationStatus.FULFILLED) {
			throw new ConflictException("Allocation #" + allocation.getId() + " has already been fulfilled.");
		}
		if (allocation.getStatus() == AllocationStatus.CANCELLED) {
			throw new ConflictException("Cancelled allocation #" + allocation.getId() + " cannot be fulfilled.");
		}
		if (proof.getVerificationStatus() == DeliveryVerificationStatus.VERIFIED) {
			throw new ConflictException("Dispatch #" + task.getId() + " delivery has already been verified.");
		}
		if (task.isHasDiscrepancy() && !task.isDiscrepancyResolved()) {
			throw new ConflictException(
				"Dispatch #" + task.getId() + " has an unresolved delivery discrepancy and cannot be verified."
			);
		}
		if (task.getReportedDeliveredQty() == null
				|| task.getReportedDeliveredQty().compareTo(allocation.getAllocatedQty()) != 0) {
			throw new ConflictException(
				"Reported delivered quantity (" + task.getReportedDeliveredQty()
				+ ") must match allocated quantity (" + allocation.getAllocatedQty() + " " + need.getUnit() + ")."
			);
		}

		proof.setVerificationStatus(DeliveryVerificationStatus.VERIFIED);
		proof.setVerificationMethod(verificationMethod);
		proof.setConfirmedAt(confirmedAt);
		proof.setAcknowledgementCodeHash(null);

		if (verificationMethod == VerificationMethod.COORDINATOR_REVIEW) {
			proof.setReviewedBy(actor);
			proof.setReviewedAt(confirmedAt);
			proof.setReviewRemarks(reviewRemarks);
			proof.setRejectionReason(null);
			proof.setConfirmedBy(actor);
		} else {
			proof.setConfirmedBy(null);
			proof.setRejectionReason(null);
		}

		task.setStatus(DispatchStatus.CONFIRMED);
		allocation.setStatus(AllocationStatus.FULFILLED);

		deliveryProofRepo.saveAndFlush(proof);
		dispatchTaskRepo.saveAndFlush(task);
		allocationRepo.saveAndFlush(allocation);

		QuantitySummaryDTO needSummary = quantityAccountingService.getNeedQuantitySummary(need);
		quantityAccountingService.getOfferQuantitySummary(offer);

		BigDecimal verifiedDelivered = needSummary.getVerifiedDeliveredQuantity();
		if (verifiedDelivered.compareTo(need.getQuantity()) > 0) {
			throw new ConflictException(
				"Verified delivered quantity (" + verifiedDelivered + ") would exceed required quantity ("
				+ need.getQuantity() + ")."
			);
		}

		NeedStatus previousNeedStatus = need.getStatus();
		NeedStatus updatedNeedStatus = previousNeedStatus;
		if (verifiedDelivered.compareTo(need.getQuantity()) == 0) {
			updatedNeedStatus = NeedStatus.FULFILLED;
		} else if (verifiedDelivered.compareTo(BigDecimal.ZERO) > 0
				&& previousNeedStatus != NeedStatus.EXPIRED
				&& previousNeedStatus != NeedStatus.CANCELLED
				&& previousNeedStatus != NeedStatus.REJECTED) {
			updatedNeedStatus = NeedStatus.PARTIALLY_FULFILLED;
		}

		if (updatedNeedStatus != previousNeedStatus) {
			need.setStatus(updatedNeedStatus);
			aidNeedRepo.saveAndFlush(need);
		}

		User systemOrCoordinatorActor = verificationMethod == VerificationMethod.COORDINATOR_REVIEW ? actor : null;
		String verifierLabel = verificationMethod == VerificationMethod.COORDINATOR_REVIEW
			? "Coordinator " + actor.getName()
			: "System (via recipient acknowledgement submitted by " + actor.getName() + ")";

		auditService.recordEvent(
			systemOrCoordinatorActor,
			DispatchSupport.ENTITY_TYPE_DISPATCH,
			task.getId(),
			"DELIVERY_CONFIRMED",
			"Delivery verified for Dispatch #" + task.getId() + " (" + allocation.getAllocatedQty() + " "
				+ need.getUnit() + ") via " + verificationMethod.name() + " by " + verifierLabel + "."
		);

		auditService.recordEvent(
			systemOrCoordinatorActor,
			"Allocation",
			allocation.getId(),
			"ALLOCATION_FULFILLED",
			"Allocation #" + allocation.getId() + " marked FULFILLED (" + allocation.getAllocatedQty() + " "
				+ need.getUnit() + ") after verified delivery of Dispatch #" + task.getId() + "."
		);

		if (updatedNeedStatus == NeedStatus.FULFILLED) {
			auditService.recordEvent(
				systemOrCoordinatorActor,
				NeedValidationSupport.ENTITY_TYPE_NEED,
				need.getId(),
				"NEED_FULFILLED",
				"Community need #" + need.getId() + " is now FULFILLED (" + verifiedDelivered + " / "
					+ need.getQuantity() + " " + need.getUnit() + " verified delivered)."
			);
		} else if (verifiedDelivered.compareTo(BigDecimal.ZERO) > 0) {
			auditService.recordEvent(
				systemOrCoordinatorActor,
				NeedValidationSupport.ENTITY_TYPE_NEED,
				need.getId(),
				"NEED_PARTIALLY_FULFILLED",
				"Community need #" + need.getId() + " verified fulfilment updated to " + verifiedDelivered
					+ " / " + need.getQuantity() + " " + need.getUnit() + " (status: " + updatedNeedStatus.name() + ")."
			);
		}

		return new FulfilmentSummaryDTO(
			needSummary.getTotalQuantity(),
			needSummary.getActiveReservedQuantity(),
			needSummary.getVerifiedDeliveredQuantity(),
			needSummary.getRemainingUnfulfilledQuantity(),
			needSummary.getRemainingAllocatableQuantity(),
			updatedNeedStatus
		);
	}
}
