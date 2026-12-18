package com.relieflink.controllers;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.relieflink.dto.VolunteerDashboardDTO;
import com.relieflink.services.VolunteerDashboardService;

@RestController
@RequestMapping("/api/volunteer/dashboard")
@PreAuthorize("hasRole('VOLUNTEER')")
public class VolunteerDashboardController {

	@Autowired
	private VolunteerDashboardService volunteerDashboardService;

	@GetMapping
	public ResponseEntity<VolunteerDashboardDTO> getDashboard(Authentication authentication) {
		return ResponseEntity.ok(volunteerDashboardService.getDashboard(authentication.getName()));
	}
}
