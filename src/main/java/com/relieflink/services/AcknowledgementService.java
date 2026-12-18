package com.relieflink.services;

import com.relieflink.dto.AcknowledgementCodeRequest;
import com.relieflink.dto.AcknowledgementCodeResponse;
import com.relieflink.dto.DeliveryDetailsDTO;

public interface AcknowledgementService {

	AcknowledgementCodeResponse generateAcknowledgementCode(Long dispatchId, String coordinatorEmail);

	DeliveryDetailsDTO submitAcknowledgementCode(
		Long dispatchId,
		String volunteerEmail,
		AcknowledgementCodeRequest request
	);
}
