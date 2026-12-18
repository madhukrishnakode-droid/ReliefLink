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

import com.relieflink.dto.MatchingNeedDTO;
import com.relieflink.dto.MatchingOfferDTO;
import com.relieflink.dto.PagedResponse;
import com.relieflink.models.UrgencyLevel;
import com.relieflink.services.ResourceMatchingService;

@RestController
@RequestMapping("/api/coordinator/matching")
@PreAuthorize("hasRole('COORDINATOR')")
public class ResourceMatchingController {

	@Autowired
	private ResourceMatchingService resourceMatchingService;

	@GetMapping("/needs")
	public ResponseEntity<PagedResponse<MatchingNeedDTO>> getEligibleNeeds(
			Authentication authentication,
			@RequestParam(required = false) String search,
			@RequestParam(required = false) String category,
			@RequestParam(required = false) String area,
			@RequestParam(required = false) UrgencyLevel urgency,
			@RequestParam(required = false) String unit,
			@RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "10") int size,
			@RequestParam(defaultValue = "priority") String sort) {
		return ResponseEntity.ok(
			resourceMatchingService.getEligibleNeeds(
				authentication.getName(), search, category, area, urgency, unit, page, size, sort
			)
		);
	}

	@GetMapping("/needs/{needId}/offers")
	public ResponseEntity<PagedResponse<MatchingOfferDTO>> getMatchingOffersForNeed(
			@PathVariable Long needId,
			Authentication authentication,
			@RequestParam(required = false) String search,
			@RequestParam(required = false) String area,
			@RequestParam(defaultValue = "false") boolean sameAreaOnly,
			@RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "10") int size) {
		return ResponseEntity.ok(
			resourceMatchingService.getMatchingOffersForNeed(
				authentication.getName(), needId, search, area, sameAreaOnly, page, size
			)
		);
	}
}
