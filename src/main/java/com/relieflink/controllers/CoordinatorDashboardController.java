package com.relieflink.controllers;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.relieflink.dto.CoordinatorDashboardDTO;
import com.relieflink.services.CoordinatorDashboardService;

@RestController
@RequestMapping("/api/coordinator/dashboard")
@PreAuthorize("hasRole('COORDINATOR')")
public class CoordinatorDashboardController {

	@Autowired
	private CoordinatorDashboardService coordinatorDashboardService;

	@GetMapping
	public ResponseEntity<CoordinatorDashboardDTO> getDashboard(Authentication authentication) {
		return ResponseEntity.ok(coordinatorDashboardService.getDashboard(authentication.getName()));
	}
}
