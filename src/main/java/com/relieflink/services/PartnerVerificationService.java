package com.relieflink.services;

import com.relieflink.dto.PagedResponse;
import com.relieflink.dto.PartnerCertificateResource;
import com.relieflink.dto.PartnerDetailsDTO;
import com.relieflink.dto.PartnerRejectionRequest;
import com.relieflink.dto.PartnerVerificationRequest;
import com.relieflink.models.PartnerOrganization;
import com.relieflink.models.VerificationStatus;

public interface PartnerVerificationService {

	PagedResponse<PartnerDetailsDTO> getOrganizations(
		String search,
		String type,
		String area,
		VerificationStatus status,
		int page,
		int size,
		String sort
	);

	PartnerDetailsDTO getOrganizationById(Long id);

	PagedResponse<PartnerDetailsDTO> getVerifiedOrganizations(
		String search,
		String type,
		String area,
		int page,
		int size,
		String sort
	);

	PartnerDetailsDTO getVerifiedOrganizationById(Long id);

	PartnerDetailsDTO approveOrganization(Long id, String adminEmail, PartnerVerificationRequest request);

	PartnerDetailsDTO rejectOrganization(Long id, String adminEmail, PartnerRejectionRequest request);

	PartnerOrganization requireVerifiedPartner(String partnerEmail);

	PartnerCertificateResource getOrganizationCertificate(Long id);
}
