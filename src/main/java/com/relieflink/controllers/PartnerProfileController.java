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
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.relieflink.dto.PartnerCertificateResource;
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

	@PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
	public ResponseEntity<PartnerResponse> registerOrganization(
			Authentication authentication,
			@Valid @RequestBody PartnerRequest request) {
		PartnerResponse created = partnerProfileService.registerOrganization(authentication.getName(), request);
		return ResponseEntity.status(HttpStatus.CREATED).body(created);
	}

	@PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	public ResponseEntity<PartnerResponse> registerOrganizationWithCertificate(
			Authentication authentication,
			@Valid @RequestPart("data") PartnerRequest request,
			@RequestPart(value = "certificate", required = false) MultipartFile certificateFile) {
		PartnerResponse created = partnerProfileService.registerOrganization(
			authentication.getName(), request, certificateFile
		);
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

	@PostMapping(value = "/me/certificate", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	public ResponseEntity<PartnerResponse> uploadMyCertificate(
			Authentication authentication,
			@RequestParam(value = "certificateNumber", required = false) String certificateNumber,
			@RequestPart("certificate") MultipartFile certificateFile) {
		return ResponseEntity.ok(
			partnerProfileService.uploadMyCertificate(authentication.getName(), certificateNumber, certificateFile)
		);
	}

	@GetMapping("/me/certificate")
	public ResponseEntity<byte[]> downloadMyCertificate(Authentication authentication) {
		PartnerCertificateResource resource = partnerProfileService.getMyCertificate(authentication.getName());
		HttpHeaders headers = new HttpHeaders();
		headers.setContentType(MediaType.parseMediaType(resource.contentType()));
		headers.setContentDisposition(
			ContentDisposition.inline().filename(resource.fileName()).build()
		);
		headers.setCacheControl(CacheControl.noStore());
		headers.set("X-Content-Type-Options", "nosniff");
		return new ResponseEntity<>(resource.content(), headers, HttpStatus.OK);
	}

	@PostMapping("/me/resubmit")
	public ResponseEntity<PartnerResponse> resubmitOrganization(Authentication authentication) {
		return ResponseEntity.ok(partnerProfileService.resubmitOrganization(authentication.getName()));
	}
}
