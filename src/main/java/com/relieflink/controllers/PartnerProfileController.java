package com.relieflink.controllers;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.relieflink.dto.PartnerRequest;
import com.relieflink.dto.PartnerResponse;
import com.relieflink.services.PartnerProfileService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/partners")
@PreAuthorize("hasRole('PARTNER')")
public class PartnerProfileController {

	@Autowired
	private PartnerProfileService partnerProfileService;

	@PostMapping
	public ResponseEntity<PartnerResponse> registerOrganization(
			Authentication authentication,
			@Valid @RequestBody PartnerRequest request) {
		PartnerResponse created = partnerProfileService.registerOrganization(authentication.getName(), request);
		return ResponseEntity.status(HttpStatus.CREATED).body(created);
	}

	@GetMapping("/me")
	public ResponseEntity<PartnerResponse> getMyOrganization(Authentication authentication) {
		return ResponseEntity.ok(partnerProfileService.getMyOrganization(authentication.getName()));
	}

	@PutMapping("/me")
	public ResponseEntity<PartnerResponse> updateMyOrganization(
			Authentication authentication,
			@Valid @RequestBody PartnerRequest request) {
		return ResponseEntity.ok(partnerProfileService.updateMyOrganization(authentication.getName(), request));
	}

	@PostMapping("/me/resubmit")
	public ResponseEntity<PartnerResponse> resubmitOrganization(Authentication authentication) {
		return ResponseEntity.ok(partnerProfileService.resubmitOrganization(authentication.getName()));
	}
}
