package com.sample.reliefLink.offer.controller;

import com.sample.reliefLink.offer.dto.CoordinatorOfferResponseDTO;
import com.sample.reliefLink.offer.dto.PagedResponseDTO;
import com.sample.reliefLink.offer.enums.ResourceCategory;
import com.sample.reliefLink.offer.service.ResourceOfferService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/coordinator/offers")
@PreAuthorize("hasRole('COORDINATOR')")
@SecurityRequirement(name = "bearerAuth")
@Tag(name = "Field Coordinator Catalogue", description = "Authorized read-only resource catalogue for Field Coordinators")
public class CoordinatorCatalogueController {

    private final ResourceOfferService offerService;

    public CoordinatorCatalogueController(ResourceOfferService offerService) {
        this.offerService = offerService;
    }

    @GetMapping
    @Operation(summary = "Browse eligible, verified, unexpired resource offers available for allocation")
    public ResponseEntity<PagedResponseDTO<CoordinatorOfferResponseDTO>> browseEligibleOffers(
            @RequestParam(required = false) ResourceCategory category,
            @RequestParam(required = false) String area,
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "availableUntil") String sortBy,
            @RequestParam(defaultValue = "asc") String sortDir) {
        return ResponseEntity.ok(offerService.getCoordinatorCatalogue(
                category, area, keyword, page, size, sortBy, sortDir));
    }
}
