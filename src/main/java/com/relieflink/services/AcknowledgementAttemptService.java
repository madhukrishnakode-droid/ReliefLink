package com.relieflink.services;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.relieflink.models.DeliveryProof;
import com.relieflink.models.User;
import com.relieflink.repos.DeliveryProofRepo;

@Service
public class AcknowledgementAttemptService {

	@Autowired
	private DeliveryProofRepo deliveryProofRepo;

	@Autowired
	private AuditService auditService;

	@Transactional(propagation = Propagation.REQUIRES_NEW)
	public int recordFailedAttempt(Long proofId, User volunteerActor, Long dispatchId) {
		DeliveryProof proof = deliveryProofRepo.findById(proofId).orElse(null);
		if (proof == null) {
			return 0;
		}
		int nextCount = proof.getAcknowledgementAttemptCount() + 1;
		proof.setAcknowledgementAttemptCount(nextCount);
		deliveryProofRepo.saveAndFlush(proof);

		auditService.recordEvent(
			volunteerActor,
			DispatchSupport.ENTITY_TYPE_DISPATCH,
			dispatchId,
			"ACKNOWLEDGEMENT_FAILED_ATTEMPT",
			"Failed acknowledgement code verification attempt #" + nextCount
				+ " for Dispatch #" + dispatchId + "."
		);
		return nextCount;
	}
}
