package com.relieflink.controllers;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.relieflink.dto.AllocationDetailsDTO;
import com.relieflink.dto.AllocationResponse;
import com.relieflink.dto.PagedResponse;
import com.relieflink.models.AllocationStatus;
import com.relieflink.services.AllocationService;

@RestController
@RequestMapping("/api/partner/allocations")
@PreAuthorize("hasRole('PARTNER')")
public class PartnerAllocationController {

	@Autowired
	private AllocationService allocationService;

	@GetMapping
	public ResponseEntity<PagedResponse<AllocationResponse>> getMyAllocations(
			Authentication authentication,
			@RequestParam(required = false) String search,
			@RequestParam(required = false) AllocationStatus status,
			@RequestParam(required = false) String category,
			@RequestParam(required = false) Long offerId,
			@RequestParam(defaultValue = "false") boolean activeOnly,
			@RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "10") int size,
			@RequestParam(defaultValue = "createdAt,desc") String sort) {
		return ResponseEntity.ok(
			allocationService.getPartnerAllocations(
				authentication.getName(), search, status, category, offerId, activeOnly, page, size, sort
			)
		);
	}

	@GetMapping("/{id}")
	public ResponseEntity<AllocationDetailsDTO> getMyAllocationById(
			@PathVariable Long id,
			Authentication authentication) {
		return ResponseEntity.ok(
			allocationService.getPartnerAllocationById(authentication.getName(), id)
		);
	}
}
