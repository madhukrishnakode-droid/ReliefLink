package com.relieflink.controllers;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.relieflink.dto.PagedResponse;
import com.relieflink.dto.PartnerCertificateResource;
import com.relieflink.dto.PartnerDetailsDTO;
import com.relieflink.dto.PartnerRejectionRequest;
import com.relieflink.dto.PartnerVerificationRequest;
import com.relieflink.models.VerificationStatus;
import com.relieflink.services.PartnerVerificationService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/admin/partners")
@PreAuthorize("hasRole('ADMIN')")
public class AdminPartnerController {

	@Autowired
	private PartnerVerificationService partnerVerificationService;

	@GetMapping
	public ResponseEntity<PagedResponse<PartnerDetailsDTO>> getOrganizations(
			@RequestParam(required = false) String search,
			@RequestParam(required = false) String type,
			@RequestParam(required = false) String area,
			@RequestParam(required = false) VerificationStatus status,
			@RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "10") int size,
			@RequestParam(defaultValue = "createdAt,desc") String sort) {
		return ResponseEntity.ok(
			partnerVerificationService.getOrganizations(search, type, area, status, page, size, sort)
		);
	}

	@GetMapping("/{id}")
	public ResponseEntity<PartnerDetailsDTO> getOrganizationById(@PathVariable Long id) {
		return ResponseEntity.ok(partnerVerificationService.getOrganizationById(id));
	}

	@GetMapping("/{id}/certificate")
	public ResponseEntity<byte[]> downloadOrganizationCertificate(@PathVariable Long id) {
		PartnerCertificateResource resource = partnerVerificationService.getOrganizationCertificate(id);
		HttpHeaders headers = new HttpHeaders();
		headers.setContentType(MediaType.parseMediaType(resource.contentType()));
		headers.setContentDisposition(
			ContentDisposition.inline().filename(resource.fileName()).build()
		);
		headers.setCacheControl(CacheControl.noStore());
		headers.set("X-Content-Type-Options", "nosniff");
		return new ResponseEntity<>(resource.content(), headers, HttpStatus.OK);
	}

	@PatchMapping("/{id}/approve")
	public ResponseEntity<PartnerDetailsDTO> approveOrganization(
			@PathVariable Long id,
			Authentication authentication,
			@Valid @RequestBody(required = false) PartnerVerificationRequest request) {
		return ResponseEntity.ok(
			partnerVerificationService.approveOrganization(id, authentication.getName(), request)
		);
	}

	@PatchMapping("/{id}/reject")
	public ResponseEntity<PartnerDetailsDTO> rejectOrganization(
			@PathVariable Long id,
			Authentication authentication,
			@Valid @RequestBody PartnerRejectionRequest request) {
		return ResponseEntity.ok(
			partnerVerificationService.rejectOrganization(id, authentication.getName(), request)
		);
	}
}
