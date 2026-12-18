package com.relieflink.services;

import com.relieflink.dto.NeedCancellationRequest;
import com.relieflink.dto.NeedDetailsDTO;
import com.relieflink.dto.NeedRejectionRequest;
import com.relieflink.dto.NeedVerificationRequest;
import com.relieflink.models.AidNeed;

public interface NeedVerificationService {

	NeedDetailsDTO verifyNeed(Long id, String coordinatorEmail, NeedVerificationRequest request);

	NeedDetailsDTO rejectNeed(Long id, String coordinatorEmail, NeedRejectionRequest request);

	NeedDetailsDTO cancelNeed(Long id, String coordinatorEmail, NeedCancellationRequest request);

	boolean isEligibleForMatching(Long needId);

	AidNeed requireEligibleNeed(Long needId);
}
