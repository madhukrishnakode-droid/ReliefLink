package com.relieflink.controllers;

import java.util.Map;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class RoleAccessController {

	@GetMapping("/api/admin/access")
	@PreAuthorize("hasRole('ADMIN')")
	public ResponseEntity<Map<String, Object>> adminAccess(Authentication authentication) {
		return ResponseEntity.ok(Map.of(
			"role", "ADMIN",
			"email", authentication.getName(),
			"authorized", true
		));
	}

	@GetMapping("/api/coordinator/access")
	@PreAuthorize("hasRole('COORDINATOR')")
	public ResponseEntity<Map<String, Object>> coordinatorAccess(Authentication authentication) {
		return ResponseEntity.ok(Map.of(
			"role", "COORDINATOR",
			"email", authentication.getName(),
			"authorized", true
		));
	}

	@GetMapping("/api/partner/access")
	@PreAuthorize("hasRole('PARTNER')")
	public ResponseEntity<Map<String, Object>> partnerAccess(Authentication authentication) {
		return ResponseEntity.ok(Map.of(
			"role", "PARTNER",
			"email", authentication.getName(),
			"authorized", true
		));
	}

	@GetMapping("/api/volunteer/access")
	@PreAuthorize("hasRole('VOLUNTEER')")
	public ResponseEntity<Map<String, Object>> volunteerAccess(Authentication authentication) {
		return ResponseEntity.ok(Map.of(
			"role", "VOLUNTEER",
			"email", authentication.getName(),
			"authorized", true
		));
	}
}
