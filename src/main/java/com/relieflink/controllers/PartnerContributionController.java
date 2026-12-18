package com.relieflink.controllers;

import java.time.LocalDateTime;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.relieflink.dto.ContributionDTO;
import com.relieflink.dto.PagedResponse;
import com.relieflink.services.DeliveryProofService;

@RestController
@RequestMapping("/api/partner/contributions")
@PreAuthorize("hasRole('PARTNER')")
public class PartnerContributionController {

	@Autowired
	private DeliveryProofService deliveryProofService;

	@GetMapping
	public ResponseEntity<PagedResponse<ContributionDTO>> getMyContributions(
			Authentication authentication,
			@RequestParam(required = false) String search,
			@RequestParam(required = false) String category,
			@RequestParam(required = false) Long offerId,
			@RequestParam(required = false) String area,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime from,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime to,
			@RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "10") int size,
			@RequestParam(defaultValue = "confirmedAt,desc") String sort) {
		return ResponseEntity.ok(
			deliveryProofService.getPartnerContributions(
				authentication.getName(), search, category, offerId, area, from, to, page, size, sort
			)
		);
	}
}
