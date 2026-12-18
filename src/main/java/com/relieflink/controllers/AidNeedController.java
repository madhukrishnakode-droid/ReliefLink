package com.relieflink.controllers;

import java.time.LocalDateTime;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.relieflink.dto.NeedCancellationRequest;
import com.relieflink.dto.NeedDTO;
import com.relieflink.dto.NeedDetailsDTO;
import com.relieflink.dto.NeedRejectionRequest;
import com.relieflink.dto.NeedRequest;
import com.relieflink.dto.NeedVerificationRequest;
import com.relieflink.dto.PagedResponse;
import com.relieflink.models.NeedStatus;
import com.relieflink.models.UrgencyLevel;
import com.relieflink.services.AidNeedService;
import com.relieflink.services.NeedVerificationService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/coordinator/needs")
@PreAuthorize("hasRole('COORDINATOR')")
public class AidNeedController {

	@Autowired
	private AidNeedService aidNeedService;

	@Autowired
	private NeedVerificationService needVerificationService;

	@PostMapping
	public ResponseEntity<NeedDetailsDTO> createNeed(
			Authentication authentication,
			@Valid @RequestBody NeedRequest request) {
		NeedDetailsDTO created = aidNeedService.createNeed(authentication.getName(), request);
		return ResponseEntity.status(HttpStatus.CREATED).body(created);
	}

	@GetMapping
	public ResponseEntity<PagedResponse<NeedDTO>> getNeeds(
			Authentication authentication,
			@RequestParam(required = false) String search,
			@RequestParam(required = false) String category,
			@RequestParam(required = false) UrgencyLevel urgency,
			@RequestParam(required = false) NeedStatus status,
			@RequestParam(required = false) String area,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime from,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime to,
			@RequestParam(defaultValue = "false") boolean activeOnly,
			@RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "10") int size,
			@RequestParam(defaultValue = "createdAt,desc") String sort) {
		return ResponseEntity.ok(
			aidNeedService.getNeeds(
				authentication.getName(),
				search,
				category,
				urgency,
				status,
				area,
				from,
				to,
				activeOnly,
				page,
				size,
				sort
			)
		);
	}

	@GetMapping("/{id}")
	public ResponseEntity<NeedDetailsDTO> getNeedById(@PathVariable Long id, Authentication authentication) {
		return ResponseEntity.ok(aidNeedService.getNeedById(authentication.getName(), id));
	}

	@PutMapping("/{id}")
	public ResponseEntity<NeedDetailsDTO> updateNeed(
			@PathVariable Long id,
			Authentication authentication,
			@Valid @RequestBody NeedRequest request) {
		return ResponseEntity.ok(aidNeedService.updateNeed(id, authentication.getName(), request));
	}

	@PatchMapping("/{id}/verify")
	public ResponseEntity<NeedDetailsDTO> verifyNeed(
			@PathVariable Long id,
			Authentication authentication,
			@Valid @RequestBody(required = false) NeedVerificationRequest request) {
		return ResponseEntity.ok(needVerificationService.verifyNeed(id, authentication.getName(), request));
	}

	@PatchMapping("/{id}/reject")
	public ResponseEntity<NeedDetailsDTO> rejectNeed(
			@PathVariable Long id,
			Authentication authentication,
			@Valid @RequestBody NeedRejectionRequest request) {
		return ResponseEntity.ok(needVerificationService.rejectNeed(id, authentication.getName(), request));
	}

	@PatchMapping("/{id}/cancel")
	public ResponseEntity<NeedDetailsDTO> cancelNeed(
			@PathVariable Long id,
			Authentication authentication,
			@Valid @RequestBody NeedCancellationRequest request) {
		return ResponseEntity.ok(needVerificationService.cancelNeed(id, authentication.getName(), request));
	}
}
