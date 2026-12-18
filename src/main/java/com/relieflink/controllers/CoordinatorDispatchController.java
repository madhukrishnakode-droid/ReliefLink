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
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.relieflink.dto.DispatchCancellationRequest;
import com.relieflink.dto.DispatchDetailsDTO;
import com.relieflink.dto.DispatchReassignmentRequest;
import com.relieflink.dto.DispatchReplanRequest;
import com.relieflink.dto.DispatchRequest;
import com.relieflink.dto.DispatchRescheduleRequest;
import com.relieflink.dto.DispatchResponse;
import com.relieflink.dto.EligibleAllocationDTO;
import com.relieflink.dto.PagedResponse;
import com.relieflink.models.DispatchStatus;
import com.relieflink.models.UrgencyLevel;
import com.relieflink.services.DispatchService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/coordinator/dispatch")
@PreAuthorize("hasRole('COORDINATOR')")
public class CoordinatorDispatchController {

	@Autowired
	private DispatchService dispatchService;

	@GetMapping("/eligible-allocations")
	public ResponseEntity<PagedResponse<EligibleAllocationDTO>> getEligibleAllocations(
			Authentication authentication,
			@RequestParam(required = false) String search,
			@RequestParam(required = false) String category,
			@RequestParam(required = false) UrgencyLevel urgency,
			@RequestParam(required = false) String area,
			@RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "10") int size,
			@RequestParam(defaultValue = "createdAt,desc") String sort) {
		return ResponseEntity.ok(
			dispatchService.getEligibleAllocationsForDispatch(
				authentication.getName(), search, category, urgency, area, page, size, sort
			)
		);
	}

	@PostMapping
	public ResponseEntity<DispatchDetailsDTO> createDispatch(
			@Valid @RequestBody DispatchRequest request,
			Authentication authentication) {
		DispatchDetailsDTO created = dispatchService.createDispatch(authentication.getName(), request);
		return ResponseEntity.status(HttpStatus.CREATED).body(created);
	}

	@GetMapping
	public ResponseEntity<PagedResponse<DispatchResponse>> getDispatches(
			Authentication authentication,
			@RequestParam(required = false) String search,
			@RequestParam(required = false) Long volunteerId,
			@RequestParam(required = false) Long partnerId,
			@RequestParam(required = false) String category,
			@RequestParam(required = false) String area,
			@RequestParam(required = false) DispatchStatus status,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime from,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime to,
			@RequestParam(required = false) Boolean overdue,
			@RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "10") int size,
			@RequestParam(defaultValue = "plannedDeliveryAt,asc") String sort) {
		return ResponseEntity.ok(
			dispatchService.getCoordinatorDispatches(
				authentication.getName(), search, volunteerId, partnerId, category, area, status, from, to, overdue, page, size, sort
			)
		);
	}

	@GetMapping("/{id}")
	public ResponseEntity<DispatchDetailsDTO> getDispatchById(@PathVariable Long id, Authentication authentication) {
		return ResponseEntity.ok(dispatchService.getCoordinatorDispatchById(authentication.getName(), id));
	}

	@PatchMapping("/{id}/reassign")
	public ResponseEntity<DispatchDetailsDTO> reassignVolunteer(
			@PathVariable Long id,
			@Valid @RequestBody DispatchReassignmentRequest request,
			Authentication authentication) {
		return ResponseEntity.ok(
			dispatchService.reassignVolunteer(id, authentication.getName(), request)
		);
	}

	@PatchMapping("/{id}/reschedule")
	public ResponseEntity<DispatchDetailsDTO> rescheduleDispatch(
			@PathVariable Long id,
			@Valid @RequestBody DispatchRescheduleRequest request,
			Authentication authentication) {
		return ResponseEntity.ok(
			dispatchService.rescheduleDispatch(id, authentication.getName(), request)
		);
	}

	@PatchMapping("/{id}/cancel")
	public ResponseEntity<DispatchDetailsDTO> cancelDispatch(
			@PathVariable Long id,
			@Valid @RequestBody DispatchCancellationRequest request,
			Authentication authentication) {
		return ResponseEntity.ok(
			dispatchService.cancelDispatch(id, authentication.getName(), request)
		);
	}

	@PatchMapping("/{id}/replan")
	public ResponseEntity<DispatchDetailsDTO> replanDispatch(
			@PathVariable Long id,
			@Valid @RequestBody DispatchReplanRequest request,
			Authentication authentication) {
		return ResponseEntity.ok(
			dispatchService.replanDispatch(id, authentication.getName(), request)
		);
	}
}
