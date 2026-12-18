package com.relieflink.services;

import java.time.LocalDateTime;

import org.springframework.web.multipart.MultipartFile;

import com.relieflink.dto.ContributionDTO;
import com.relieflink.dto.DeliveryDetailsDTO;
import com.relieflink.dto.DeliveryProofRequest;
import com.relieflink.dto.DeliveryRejectionRequest;
import com.relieflink.dto.DeliveryReviewRequest;
import com.relieflink.dto.DispatchResponse;
import com.relieflink.dto.PagedResponse;
import com.relieflink.dto.ReviewRequestDTO;
import com.relieflink.models.DeliveryVerificationStatus;
import com.relieflink.models.VerificationMethod;

public interface DeliveryProofService {

	record EvidenceResource(byte[] content, String contentType, String fileName) {
	}

	DeliveryDetailsDTO submitDeliveryProof(
		Long taskId,
		String volunteerEmail,
		DeliveryProofRequest request,
		MultipartFile file
	);

	DeliveryDetailsDTO requestCoordinatorReview(
		Long taskId,
		String volunteerEmail,
		ReviewRequestDTO request
	);

	PagedResponse<DispatchResponse> getCoordinatorDeliveries(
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
		String sort
	);

	DeliveryDetailsDTO getCoordinatorDeliveryDetails(Long dispatchId);

	DeliveryDetailsDTO getCoordinatorDeliveryDetails(String coordinatorEmail, Long dispatchId);

	DeliveryDetailsDTO getVolunteerDeliveryDetails(Long dispatchId, String volunteerEmail);

	DeliveryDetailsDTO confirmDelivery(
		Long dispatchId,
		String coordinatorEmail,
		DeliveryReviewRequest request
	);

	DeliveryDetailsDTO rejectDeliveryEvidence(
		Long dispatchId,
		String coordinatorEmail,
		DeliveryRejectionRequest request
	);

	PagedResponse<ContributionDTO> getPartnerContributions(
		String partnerEmail,
		String search,
		String category,
		Long offerId,
		String area,
		LocalDateTime from,
		LocalDateTime to,
		int page,
		int size,
		String sort
	);

	EvidenceResource loadEvidenceFile(Long dispatchId, String requesterEmail);
}
