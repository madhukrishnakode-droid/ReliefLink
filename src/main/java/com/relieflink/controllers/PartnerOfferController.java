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

import com.relieflink.dto.OfferDTO;
import com.relieflink.dto.OfferWithdrawalRequest;
import com.relieflink.dto.PagedResponse;
import com.relieflink.dto.ResourceOfferDetailsDTO;
import com.relieflink.dto.ResourceOfferRequest;
import com.relieflink.models.OfferStatus;
import com.relieflink.services.ResourceOfferService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/partner/offers")
@PreAuthorize("hasRole('PARTNER')")
public class PartnerOfferController {

	@Autowired
	private ResourceOfferService resourceOfferService;

	@PostMapping
	public ResponseEntity<ResourceOfferDetailsDTO> createOffer(
			Authentication authentication,
			@Valid @RequestBody ResourceOfferRequest request) {
		ResourceOfferDetailsDTO created = resourceOfferService.createOffer(authentication.getName(), request);
		return ResponseEntity.status(HttpStatus.CREATED).body(created);
	}

	@GetMapping
	public ResponseEntity<PagedResponse<OfferDTO>> getMyOffers(
			Authentication authentication,
			@RequestParam(required = false) String search,
			@RequestParam(required = false) String category,
			@RequestParam(required = false) String unit,
			@RequestParam(required = false) String area,
			@RequestParam(required = false) OfferStatus status,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime from,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime to,
			@RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "10") int size,
			@RequestParam(defaultValue = "createdAt,desc") String sort) {
		return ResponseEntity.ok(
			resourceOfferService.getMyOffers(
				authentication.getName(), search, category, unit, area, status, from, to, page, size, sort
			)
		);
	}

	@GetMapping("/{id}")
	public ResponseEntity<ResourceOfferDetailsDTO> getMyOfferById(
			Authentication authentication,
			@PathVariable Long id) {
		return ResponseEntity.ok(resourceOfferService.getMyOfferById(authentication.getName(), id));
	}

	@PutMapping("/{id}")
	public ResponseEntity<ResourceOfferDetailsDTO> updateOffer(
			Authentication authentication,
			@PathVariable Long id,
			@Valid @RequestBody ResourceOfferRequest request) {
		return ResponseEntity.ok(resourceOfferService.updateOffer(authentication.getName(), id, request));
	}

	@PatchMapping("/{id}/withdraw")
	public ResponseEntity<ResourceOfferDetailsDTO> withdrawOffer(
			Authentication authentication,
			@PathVariable Long id,
			@Valid @RequestBody OfferWithdrawalRequest request) {
		return ResponseEntity.ok(resourceOfferService.withdrawOffer(authentication.getName(), id, request));
	}
}
