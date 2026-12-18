package com.relieflink.services;

import java.time.LocalDateTime;

import com.relieflink.dto.FulfilmentSummaryDTO;
import com.relieflink.models.AidNeed;
import com.relieflink.models.Allocation;
import com.relieflink.models.DeliveryProof;
import com.relieflink.models.DispatchTask;
import com.relieflink.models.ResourceOffer;
import com.relieflink.models.User;
import com.relieflink.models.VerificationMethod;

public interface FulfilmentService {

	FulfilmentSummaryDTO confirmVerifiedFulfilment(
		DispatchTask task,
		DeliveryProof proof,
		Allocation allocation,
		AidNeed need,
		ResourceOffer offer,
		User actor,
		VerificationMethod verificationMethod,
		String reviewRemarks,
		LocalDateTime confirmedAt
	);
}
