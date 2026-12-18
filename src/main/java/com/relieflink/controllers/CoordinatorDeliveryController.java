package com.relieflink.controllers;

import java.time.LocalDateTime;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.CacheControl;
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
import org.springframework.web.bind.annotation.RestController;

import com.relieflink.dto.AcknowledgementCodeResponse;
import com.relieflink.dto.DeliveryDetailsDTO;
import com.relieflink.dto.DeliveryRejectionRequest;
import com.relieflink.dto.DeliveryReviewRequest;
import com.relieflink.dto.DispatchResponse;
import com.relieflink.dto.PagedResponse;
import com.relieflink.models.DeliveryVerificationStatus;
import com.relieflink.models.VerificationMethod;
import com.relieflink.services.AcknowledgementService;
import com.relieflink.services.DeliveryProofService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/coordinator")
@PreAuthorize("hasRole('COORDINATOR')")
public class CoordinatorDeliveryController {

	@Autowired
	private AcknowledgementService acknowledgementService;

	@Autowired
	private DeliveryProofService deliveryProofService;

	@PostMapping("/dispatch/{id}/acknowledgement-code")
	public ResponseEntity<AcknowledgementCodeResponse> generateAcknowledgementCode(
			@PathVariable Long id,
			Authentication authentication) {
		AcknowledgementCodeResponse response = acknowledgementService.generateAcknowledgementCode(
			id,
			authentication.getName()
		);
		return ResponseEntity.ok()
			.cacheControl(CacheControl.noStore())
			.header(HttpHeaders.PRAGMA, "no-cache")
			.body(response);
	}

	@GetMapping("/deliveries/pending")
	public ResponseEntity<PagedResponse<DispatchResponse>> getPendingDeliveries(
			Authentication authentication,
			@RequestParam(required = false) String search,
			@RequestParam(required = false) DeliveryVerificationStatus verificationStatus,
			@RequestParam(required = false) VerificationMethod verificationMethod,
			@RequestParam(required = false) Long volunteerId,
			@RequestParam(required = false) Long partnerId,
			@RequestParam(required = false) String category,
			@RequestParam(required = false) String area,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime deliveredFrom,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime deliveredTo,
			@RequestParam(required = false) Boolean hasDiscrepancy,
			@RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "10") int size,
			@RequestParam(defaultValue = "deliveredAt,asc") String sort) {
		return ResponseEntity.ok(
			deliveryProofService.getCoordinatorDeliveries(
				authentication.getName(),
				true,
				search,
				verificationStatus,
				verificationMethod,
				volunteerId,
				partnerId,
				category,
				area,
				deliveredFrom,
				deliveredTo,
				null,
				null,
				hasDiscrepancy,
				page,
				size,
				sort
			)
		);
	}

	@GetMapping("/deliveries")
	public ResponseEntity<PagedResponse<DispatchResponse>> getCoordinatorDeliveries(
			Authentication authentication,
			@RequestParam(required = false) String search,
			@RequestParam(required = false) DeliveryVerificationStatus verificationStatus,
			@RequestParam(required = false) VerificationMethod verificationMethod,
			@RequestParam(required = false) Long volunteerId,
			@RequestParam(required = false) Long partnerId,
			@RequestParam(required = false) String category,
			@RequestParam(required = false) String area,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime deliveredFrom,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime deliveredTo,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime verifiedFrom,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime verifiedTo,
			@RequestParam(required = false) Boolean hasDiscrepancy,
			@RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "10") int size,
			@RequestParam(defaultValue = "deliveredAt,desc") String sort) {
		return ResponseEntity.ok(
			deliveryProofService.getCoordinatorDeliveries(
				authentication.getName(),
				false,
				search,
				verificationStatus,
				verificationMethod,
				volunteerId,
				partnerId,
				category,
				area,
				deliveredFrom,
				deliveredTo,
				verifiedFrom,
				verifiedTo,
				hasDiscrepancy,
				page,
				size,
				sort
			)
		);
	}

	@GetMapping("/deliveries/{dispatchId}")
	public ResponseEntity<DeliveryDetailsDTO> getDeliveryDetails(
			@PathVariable Long dispatchId,
			Authentication authentication) {
		return ResponseEntity.ok(
			deliveryProofService.getCoordinatorDeliveryDetails(authentication.getName(), dispatchId)
		);
	}

	@PatchMapping("/deliveries/{dispatchId}/confirm")
	public ResponseEntity<DeliveryDetailsDTO> confirmDelivery(
			@PathVariable Long dispatchId,
			@Valid @RequestBody DeliveryReviewRequest request,
			Authentication authentication) {
		return ResponseEntity.ok(
			deliveryProofService.confirmDelivery(dispatchId, authentication.getName(), request)
		);
	}

	@PatchMapping("/deliveries/{dispatchId}/reject")
	public ResponseEntity<DeliveryDetailsDTO> rejectDeliveryEvidence(
			@PathVariable Long dispatchId,
			@Valid @RequestBody DeliveryRejectionRequest request,
			Authentication authentication) {
		return ResponseEntity.ok(
			deliveryProofService.rejectDeliveryEvidence(dispatchId, authentication.getName(), request)
		);
	}

	@GetMapping("/deliveries/{dispatchId}/evidence")
	public ResponseEntity<byte[]> downloadEvidence(
			@PathVariable Long dispatchId,
			Authentication authentication) {
		var resource = deliveryProofService.loadEvidenceFile(dispatchId, authentication.getName());
		return ResponseEntity.ok()
			.contentType(MediaType.parseMediaType(resource.contentType()))
			.header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + resource.fileName() + "\"")
			.header(HttpHeaders.CACHE_CONTROL, "no-store")
			.body(resource.content());
	}
}
