package com.relieflink.services;

import com.relieflink.dto.CoordinatorDashboardDTO;

public interface CoordinatorDashboardService {

	CoordinatorDashboardDTO getDashboard(String coordinatorEmail);
}
