package com.sample.reliefLink.offer.controller;

import java.security.Principal;
import java.util.List;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import com.sample.reliefLink.offer.dto.ResourceOfferRequestDTO;
import com.sample.reliefLink.offer.dto.ResourceOfferResponseDTO;
import com.sample.reliefLink.offer.dto.ResourceQuantityUpdateDTO;
import com.sample.reliefLink.offer.service.ResourceOfferService;
import com.sample.reliefLink.auth.PartnerIdentityResolver;

@RestController
@RequestMapping("/api/offers")
public class ResourceOfferController {

    private final ResourceOfferService offerService;
    private final PartnerIdentityResolver identityResolver;

    public ResourceOfferController(
            ResourceOfferService offerService,
            PartnerIdentityResolver identityResolver) {
        this.offerService = offerService;
        this.identityResolver = identityResolver;
    }

    // 1. CREATE RESOURCE OFFER

    @PostMapping
    public ResponseEntity<ResourceOfferResponseDTO> createOffer(
            @Valid @RequestBody ResourceOfferRequestDTO request,
            Principal principal) {

        Long partnerId = identityResolver.requirePartnerId(principal);

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(offerService.createOffer(
                        partnerId, request));
    }

    // 2. VIEW ALL MY RESOURCE OFFERS

    @GetMapping("/me")
    public ResponseEntity<List<ResourceOfferResponseDTO>>
            getMyOffers(Principal principal) {

        Long partnerId = identityResolver.requirePartnerId(principal);

        return ResponseEntity.ok(
                offerService.getMyOffers(partnerId));
    }

    // 3. VIEW INDIVIDUAL RESOURCE OFFER

    @GetMapping("/{id}")
    public ResponseEntity<ResourceOfferResponseDTO> getOffer(
            @PathVariable Long id,
            Principal principal) {

        Long partnerId = identityResolver.requirePartnerId(principal);

        return ResponseEntity.ok(
                offerService.getOfferById(id, partnerId));
    }

    // 4. UPDATE RESOURCE QUANTITY

    @PatchMapping("/{id}/quantity")
    public ResponseEntity<ResourceOfferResponseDTO> updateQuantity(
            @PathVariable Long id,
            @Valid @RequestBody ResourceQuantityUpdateDTO request,
            Principal principal) {

        Long partnerId = identityResolver.requirePartnerId(principal);

        return ResponseEntity.ok(
                offerService.updateQuantity(
                        id, partnerId, request));
    }

    // 5. CANCEL RESOURCE OFFER

    @PatchMapping("/{id}/cancel")
    public ResponseEntity<ResourceOfferResponseDTO> cancelOffer(
            @PathVariable Long id,
            Principal principal) {

        Long partnerId = identityResolver.requirePartnerId(principal);

        return ResponseEntity.ok(
                offerService.cancelOffer(id, partnerId));
    }

}