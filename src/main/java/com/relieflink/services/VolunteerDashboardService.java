package com.relieflink.services;

import com.relieflink.dto.VolunteerDashboardDTO;

public interface VolunteerDashboardService {

	VolunteerDashboardDTO getDashboard(String volunteerEmail);
}
