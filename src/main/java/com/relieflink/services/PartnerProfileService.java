package com.relieflink.services;

import org.springframework.web.multipart.MultipartFile;

import com.relieflink.dto.PartnerCertificateResource;
import com.relieflink.dto.PartnerRequest;
import com.relieflink.dto.PartnerResponse;

public interface PartnerProfileService {

	PartnerResponse registerOrganization(String userEmail, PartnerRequest request);

	PartnerResponse registerOrganization(String userEmail, PartnerRequest request, MultipartFile certificateFile);

	PartnerResponse getMyOrganization(String userEmail);

	PartnerResponse updateMyOrganization(String userEmail, PartnerRequest request);

	PartnerResponse uploadMyCertificate(String userEmail, String certificateNumber, MultipartFile certificateFile);

	PartnerCertificateResource getMyCertificate(String userEmail);

	PartnerResponse resubmitOrganization(String userEmail);
}
