package com.relieflink.services;

import com.relieflink.dto.AdminDashboardDTO;

public interface AdminDashboardService {

	AdminDashboardDTO getDashboard(String adminEmail);
}
