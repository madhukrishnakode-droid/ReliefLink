package com.sample.reliefLink.partner.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import com.sample.reliefLink.partner.dto.PartnerVerificationDTO;
import jakarta.validation.Valid;

import com.sample.reliefLink.partner.dto.PartnerRequestDTO;
import com.sample.reliefLink.partner.dto.PartnerResponseDTO;
import com.sample.reliefLink.partner.service.PartnerService;

@RestController
@RequestMapping("/api/partners")
public class PartnerController {

    private final PartnerService partnerService;

    public PartnerController(PartnerService partnerService) {
        this.partnerService = partnerService;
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
            @Valid @RequestBody PartnerVerificationDTO request) {

        return ResponseEntity.ok(
                partnerService.verifyPartner(id, request));
    }
}
