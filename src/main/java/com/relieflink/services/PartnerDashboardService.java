package com.relieflink.services;

import com.relieflink.dto.PartnerDashboardDTO;

public interface PartnerDashboardService {

	PartnerDashboardDTO getDashboard(String partnerEmail);
}
