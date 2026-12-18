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

import com.relieflink.dto.AllocationCancellationRequest;
import com.relieflink.dto.AllocationDetailsDTO;
import com.relieflink.dto.AllocationRequest;
import com.relieflink.dto.AllocationResponse;
import com.relieflink.dto.PagedResponse;
import com.relieflink.models.AllocationStatus;
import com.relieflink.services.AllocationService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/coordinator/allocations")
@PreAuthorize("hasRole('COORDINATOR')")
public class CoordinatorAllocationController {

	@Autowired
	private AllocationService allocationService;

	@PostMapping
	public ResponseEntity<AllocationResponse> createAllocation(
			@Valid @RequestBody AllocationRequest request,
			Authentication authentication) {
		AllocationResponse response = allocationService.createAllocation(authentication.getName(), request);
		return ResponseEntity.status(HttpStatus.CREATED).body(response);
	}

	@GetMapping
	public ResponseEntity<PagedResponse<AllocationResponse>> getAllocations(
			Authentication authentication,
			@RequestParam(required = false) String search,
			@RequestParam(required = false) AllocationStatus status,
			@RequestParam(required = false) String category,
			@RequestParam(required = false) String area,
			@RequestParam(required = false) Long needId,
			@RequestParam(required = false) Long offerId,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime from,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime to,
			@RequestParam(defaultValue = "false") boolean activeOnly,
			@RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "10") int size,
			@RequestParam(defaultValue = "createdAt,desc") String sort) {
		return ResponseEntity.ok(
			allocationService.getCoordinatorAllocations(
				authentication.getName(), search, status, category, area, needId, offerId, from, to, activeOnly, page, size, sort
			)
		);
	}

	@GetMapping("/{id}")
	public ResponseEntity<AllocationDetailsDTO> getAllocationById(@PathVariable Long id, Authentication authentication) {
		return ResponseEntity.ok(allocationService.getCoordinatorAllocationById(authentication.getName(), id));
	}

	@PatchMapping("/{id}/cancel")
	public ResponseEntity<AllocationDetailsDTO> cancelAllocation(
			@PathVariable Long id,
			@Valid @RequestBody AllocationCancellationRequest request,
			Authentication authentication) {
		return ResponseEntity.ok(
			allocationService.cancelAllocation(id, authentication.getName(), request)
		);
	}
}
