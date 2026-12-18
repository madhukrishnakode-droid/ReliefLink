package com.relieflink.controllers;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.relieflink.dto.AcknowledgementCodeRequest;
import com.relieflink.dto.DeliveryDetailsDTO;
import com.relieflink.dto.DeliveryDiscrepancyRequest;
import com.relieflink.dto.DeliveryProofRequest;
import com.relieflink.dto.DeliveryRequest;
import com.relieflink.dto.DispatchDetailsDTO;
import com.relieflink.dto.PickupRequest;
import com.relieflink.dto.ReviewRequestDTO;
import com.relieflink.services.AcknowledgementService;
import com.relieflink.services.DeliveryProofService;
import com.relieflink.services.DeliveryService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/volunteer/tasks")
@PreAuthorize("hasRole('VOLUNTEER')")
public class VolunteerDeliveryController {

	@Autowired
	private DeliveryService deliveryService;

	@Autowired
	private AcknowledgementService acknowledgementService;

	@Autowired
	private DeliveryProofService deliveryProofService;

	@PatchMapping("/{id}/pickup")
	public ResponseEntity<DispatchDetailsDTO> confirmPickup(
			@PathVariable Long id,
			@Valid @RequestBody(required = false) PickupRequest request,
			Authentication authentication) {
		return ResponseEntity.ok(
			deliveryService.confirmPickup(id, authentication.getName(), request)
		);
	}

	@PatchMapping("/{id}/deliver")
	public ResponseEntity<DispatchDetailsDTO> recordDelivery(
			@PathVariable Long id,
			@Valid @RequestBody DeliveryRequest request,
			Authentication authentication) {
		return ResponseEntity.ok(
			deliveryService.recordDelivery(id, authentication.getName(), request)
		);
	}

	@PostMapping("/{id}/discrepancy")
	public ResponseEntity<DeliveryDetailsDTO> reportDiscrepancy(
			@PathVariable Long id,
			@Valid @RequestBody DeliveryDiscrepancyRequest request,
			Authentication authentication) {
		return ResponseEntity.ok(
			deliveryService.reportDiscrepancy(id, authentication.getName(), request)
		);
	}

	@PostMapping("/{id}/acknowledge")
	public ResponseEntity<DeliveryDetailsDTO> submitAcknowledgement(
			@PathVariable Long id,
			@Valid @RequestBody AcknowledgementCodeRequest request,
			Authentication authentication) {
		return ResponseEntity.ok(
			acknowledgementService.submitAcknowledgementCode(id, authentication.getName(), request)
		);
	}

	@PostMapping(value = "/{id}/proof", consumes = MediaType.APPLICATION_JSON_VALUE)
	public ResponseEntity<DeliveryDetailsDTO> submitDeliveryProofJson(
			@PathVariable Long id,
			@Valid @RequestBody DeliveryProofRequest request,
			Authentication authentication) {
		return ResponseEntity.ok(
			deliveryProofService.submitDeliveryProof(id, authentication.getName(), request, null)
		);
	}

	@PostMapping(value = "/{id}/proof", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	public ResponseEntity<DeliveryDetailsDTO> submitDeliveryProofMultipart(
			@PathVariable Long id,
			@RequestParam(required = false) String remarks,
			@RequestParam(required = false) String acknowledgementNotes,
			@RequestParam(required = false) String proofUrl,
			@RequestPart(value = "file", required = false) MultipartFile file,
			Authentication authentication) {
		DeliveryProofRequest request = new DeliveryProofRequest(remarks, acknowledgementNotes, proofUrl);
		return ResponseEntity.ok(
			deliveryProofService.submitDeliveryProof(id, authentication.getName(), request, file)
		);
	}

	@PostMapping("/{id}/request-review")
	public ResponseEntity<DeliveryDetailsDTO> requestCoordinatorReview(
			@PathVariable Long id,
			@Valid @RequestBody ReviewRequestDTO request,
			Authentication authentication) {
		return ResponseEntity.ok(
			deliveryProofService.requestCoordinatorReview(id, authentication.getName(), request)
		);
	}

	@GetMapping("/{id}/evidence")
	public ResponseEntity<byte[]> downloadOwnEvidence(
			@PathVariable Long id,
			Authentication authentication) {
		var resource = deliveryProofService.loadEvidenceFile(id, authentication.getName());
		return ResponseEntity.ok()
			.contentType(MediaType.parseMediaType(resource.contentType()))
			.header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + resource.fileName() + "\"")
			.header(HttpHeaders.CACHE_CONTROL, "no-store")
			.body(resource.content());
	}
}
