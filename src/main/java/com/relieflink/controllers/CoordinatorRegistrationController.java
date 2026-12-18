package com.relieflink.controllers;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.relieflink.dto.CoordinatorResubmitRequest;
import com.relieflink.dto.UserProfileDTO;
import com.relieflink.services.AuthService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/coordinator/registration")
@PreAuthorize("hasRole('COORDINATOR')")
public class CoordinatorRegistrationController {

	@Autowired
	private AuthService authService;

	@GetMapping("/status")
	public ResponseEntity<UserProfileDTO> getRegistrationStatus(Authentication authentication) {
		return ResponseEntity.ok(authService.getCurrentUser(authentication.getName()));
	}

	@PostMapping("/resubmit")
	public ResponseEntity<UserProfileDTO> resubmitRegistration(
			Authentication authentication,
			@Valid @RequestBody CoordinatorResubmitRequest request) {
		return ResponseEntity.ok(
			authService.resubmitCoordinatorRegistration(authentication.getName(), request)
		);
	}
}
