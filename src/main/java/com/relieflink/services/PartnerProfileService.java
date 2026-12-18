package com.relieflink.services;

import com.relieflink.dto.PartnerRequest;
import com.relieflink.dto.PartnerResponse;

public interface PartnerProfileService {

	PartnerResponse registerOrganization(String userEmail, PartnerRequest request);

	PartnerResponse getMyOrganization(String userEmail);

	PartnerResponse updateMyOrganization(String userEmail, PartnerRequest request);

	PartnerResponse resubmitOrganization(String userEmail);
}
