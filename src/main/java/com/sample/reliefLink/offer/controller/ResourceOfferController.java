package com.sample.reliefLink.offer.controller;

import com.sample.reliefLink.auth.PartnerIdentityResolver;
import com.sample.reliefLink.offer.dto.PagedResponseDTO;
import com.sample.reliefLink.offer.dto.ResourceOfferRequestDTO;
import com.sample.reliefLink.offer.dto.ResourceOfferResponseDTO;
import com.sample.reliefLink.offer.dto.ResourceQuantityUpdateDTO;
import com.sample.reliefLink.offer.enums.OfferStatus;
import com.sample.reliefLink.offer.enums.ResourceCategory;
import com.sample.reliefLink.offer.service.ResourceOfferService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.time.LocalDateTime;

@RestController
@RequestMapping("/api/offers")
@PreAuthorize("hasRole('PARTNER')")
@SecurityRequirement(name = "bearerAuth")
@Tag(name = "Resource Offers", description = "Partner resource offer creation, search, quantity updates, and cancellation APIs")
public class ResourceOfferController {

    private final ResourceOfferService offerService;
    private final PartnerIdentityResolver identityResolver;

    public ResourceOfferController(
            ResourceOfferService offerService,
            PartnerIdentityResolver identityResolver) {
        this.offerService = offerService;
        this.identityResolver = identityResolver;
    }

    @PostMapping
    @Operation(summary = "Create a new resource offer (Verified partners only)")
    public ResponseEntity<ResourceOfferResponseDTO> createOffer(
            @Valid @RequestBody ResourceOfferRequestDTO request,
            Principal principal) {
        Long partnerId = identityResolver.requirePartnerId(principal);
        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(offerService.createOffer(partnerId, request, principal.getName()));
    }

    @GetMapping("/me")
    @Operation(summary = "Search, filter, sort, and paginate resource offers owned by the authenticated partner")
    public ResponseEntity<PagedResponseDTO<ResourceOfferResponseDTO>> getMyOffers(
            Principal principal,
            @RequestParam(required = false) ResourceCategory category,
            @RequestParam(required = false) OfferStatus status,
            @RequestParam(required = false) String area,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime availableFrom,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime availableUntil,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "desc") String sortDir) {
        Long partnerId = identityResolver.requirePartnerId(principal);
        return ResponseEntity.ok(offerService.getMyOffers(
                partnerId,
                category,
                status,
                area,
                keyword,
                availableFrom,
                availableUntil,
                page,
                size,
                sortBy,
                sortDir));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get a single resource offer owned by the authenticated partner")
    public ResponseEntity<ResourceOfferResponseDTO> getOffer(
            @PathVariable Long id,
            Principal principal) {
        Long partnerId = identityResolver.requirePartnerId(principal);
        return ResponseEntity.ok(offerService.getOfferById(id, partnerId));
    }

    @PatchMapping("/{id}/quantity")
    @Operation(summary = "Update total quantity of an owned offer while preserving committed allocations")
    public ResponseEntity<ResourceOfferResponseDTO> updateQuantity(
            @PathVariable Long id,
            @Valid @RequestBody ResourceQuantityUpdateDTO request,
            Principal principal) {
        Long partnerId = identityResolver.requirePartnerId(principal);
        return ResponseEntity.ok(
                offerService.updateQuantity(id, partnerId, request, principal.getName()));
    }

    @PatchMapping("/{id}/cancel")
    @Operation(summary = "Cancel an uncommitted resource offer owned by the authenticated partner")
    public ResponseEntity<ResourceOfferResponseDTO> cancelOffer(
            @PathVariable Long id,
            Principal principal) {
        Long partnerId = identityResolver.requirePartnerId(principal);
        return ResponseEntity.ok(
                offerService.cancelOffer(id, partnerId, principal.getName()));
    }
}
