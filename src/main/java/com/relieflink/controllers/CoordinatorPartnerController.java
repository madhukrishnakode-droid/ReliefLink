package com.relieflink.controllers;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.relieflink.dto.PagedResponse;
import com.relieflink.dto.PartnerDetailsDTO;
import com.relieflink.models.VerificationStatus;
import com.relieflink.services.PartnerVerificationService;

@RestController
@RequestMapping("/api/coordinator/partners")
@PreAuthorize("hasRole('COORDINATOR')")
public class CoordinatorPartnerController {

	@Autowired
	private PartnerVerificationService partnerVerificationService;

	@GetMapping
	public ResponseEntity<PagedResponse<PartnerDetailsDTO>> getVerifiedOrganizations(
			@RequestParam(required = false) String search,
			@RequestParam(required = false) String type,
			@RequestParam(required = false) String area,
			@RequestParam(required = false) VerificationStatus status,
			@RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "10") int size,
			@RequestParam(defaultValue = "createdAt,desc") String sort) {
		if (status != null && status != VerificationStatus.VERIFIED) {
			throw new AccessDeniedException(
				"Field Coordinators can only view VERIFIED partner organizations."
			);
		}
		return ResponseEntity.ok(
			partnerVerificationService.getVerifiedOrganizations(search, type, area, page, size, sort)
		);
	}

	@GetMapping("/{id}")
	public ResponseEntity<PartnerDetailsDTO> getVerifiedOrganizationById(@PathVariable Long id) {
		return ResponseEntity.ok(partnerVerificationService.getVerifiedOrganizationById(id));
	}
}
