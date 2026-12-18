package com.relieflink.controllers;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.relieflink.dto.PartnerDashboardDTO;
import com.relieflink.services.PartnerDashboardService;

@RestController
@RequestMapping("/api/partner/dashboard")
@PreAuthorize("hasRole('PARTNER')")
public class PartnerDashboardController {

	@Autowired
	private PartnerDashboardService partnerDashboardService;

	@GetMapping
	public ResponseEntity<PartnerDashboardDTO> getDashboard(Authentication authentication) {
		return ResponseEntity.ok(partnerDashboardService.getDashboard(authentication.getName()));
	}
}
