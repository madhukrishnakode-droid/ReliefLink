package com.relieflink.controllers;

import java.time.LocalDateTime;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.relieflink.dto.OfferDTO;
import com.relieflink.dto.PagedResponse;
import com.relieflink.dto.ResourceOfferDetailsDTO;
import com.relieflink.models.OfferStatus;
import com.relieflink.services.ResourceOfferService;

@RestController
@RequestMapping("/api/coordinator/offers")
@PreAuthorize("hasRole('COORDINATOR')")
public class CoordinatorOfferController {

	@Autowired
	private ResourceOfferService resourceOfferService;

	@GetMapping
	public ResponseEntity<PagedResponse<OfferDTO>> getCoordinatorOffers(
			@RequestParam(required = false) String search,
			@RequestParam(required = false) String category,
			@RequestParam(required = false) String unit,
			@RequestParam(required = false) String area,
			@RequestParam(required = false) OfferStatus status,
			@RequestParam(required = false) Long partnerId,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime from,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime to,
			@RequestParam(defaultValue = "false") boolean includeInactive,
			@RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "10") int size,
			@RequestParam(defaultValue = "availableUntil,asc") String sort) {
		return ResponseEntity.ok(
			resourceOfferService.getCoordinatorOffers(
				search, category, unit, area, status, partnerId, from, to, includeInactive, page, size, sort
			)
		);
	}

	@GetMapping("/{id}")
	public ResponseEntity<ResourceOfferDetailsDTO> getCoordinatorOfferById(@PathVariable Long id) {
		return ResponseEntity.ok(resourceOfferService.getCoordinatorOfferById(id));
	}
}
