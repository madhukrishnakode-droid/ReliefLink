package com.sample.reliefLink.partner.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import com.sample.reliefLink.partner.dto.PartnerVerificationDTO;
import jakarta.validation.Valid;

import com.sample.reliefLink.partner.dto.PartnerRequestDTO;
import com.sample.reliefLink.partner.dto.PartnerResponseDTO;
import com.sample.reliefLink.partner.service.PartnerService;
import com.sample.reliefLink.auth.PartnerIdentityResolver;
import com.sample.reliefLink.partner.dto.PartnerUpdateDTO;
import java.security.Principal;
import java.util.List;

@RestController
@RequestMapping("/api/partners")
public class PartnerController {

    private final PartnerService partnerService;
    private final PartnerIdentityResolver identityResolver;

    public PartnerController(
            PartnerService partnerService,
            PartnerIdentityResolver identityResolver) {
        this.partnerService = partnerService;
        this.identityResolver = identityResolver;
    }

    @PostMapping
    public ResponseEntity<PartnerResponseDTO> registerPartner(
            @Valid @RequestBody PartnerRequestDTO request) {

        PartnerResponseDTO response =
                partnerService.registerPartner(request);

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(response);
    }
    @PatchMapping("/{id}/verification")
    public ResponseEntity<PartnerResponseDTO> verifyPartner(
            @PathVariable Long id,
            @Valid @RequestBody PartnerVerificationDTO request,
            Principal principal) {

        return ResponseEntity.ok(
                partnerService.verifyPartner(id, request, principal.getName()));
    }

    @GetMapping("/me")
    public ResponseEntity<PartnerResponseDTO> getMyProfile(Principal principal) {
        return ResponseEntity.ok(partnerService.getMyProfile(
                identityResolver.requirePartnerId(principal)));
    }

    @PatchMapping("/me")
    public ResponseEntity<PartnerResponseDTO> updateMyProfile(
            @Valid @RequestBody PartnerUpdateDTO request,
            Principal principal) {
        return ResponseEntity.ok(partnerService.updateMyProfile(
                identityResolver.requirePartnerId(principal), request));
    }

    @GetMapping("/me/verification")
    public ResponseEntity<PartnerResponseDTO> getMyVerification(Principal principal) {
        return ResponseEntity.ok(partnerService.getVerificationStatus(
                identityResolver.requirePartnerId(principal)));
    }

    @GetMapping
    public ResponseEntity<List<PartnerResponseDTO>> getAllPartners() {
        return ResponseEntity.ok(partnerService.getAllPartners());
    }

    @GetMapping("/{id}")
    public ResponseEntity<PartnerResponseDTO> getPartnerById(
            @PathVariable Long id) {
        return ResponseEntity.ok(partnerService.getPartnerById(id));
    }
}
