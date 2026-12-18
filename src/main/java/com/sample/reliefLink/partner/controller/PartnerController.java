package com.sample.reliefLink.partner.controller;

import com.sample.reliefLink.auth.PartnerIdentityResolver;
import com.sample.reliefLink.partner.dto.PartnerRequestDTO;
import com.sample.reliefLink.partner.dto.PartnerResponseDTO;
import com.sample.reliefLink.partner.dto.PartnerUpdateDTO;
import com.sample.reliefLink.partner.dto.PartnerVerificationDTO;
import com.sample.reliefLink.partner.enums.VerificationStatus;
import com.sample.reliefLink.partner.service.PartnerService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.security.Principal;
import java.util.List;

@RestController
@RequestMapping("/api/partners")
@Tag(name = "Partner Organizations", description = "Partner registration, profile management, certificate upload, and reviewer verification APIs")
public class PartnerController {

    private final PartnerService partnerService;
    private final PartnerIdentityResolver identityResolver;

    public PartnerController(
            PartnerService partnerService,
            PartnerIdentityResolver identityResolver) {
        this.partnerService = partnerService;
        this.identityResolver = identityResolver;
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Register a new partner organization and partner user account (JSON)")
    public ResponseEntity<PartnerResponseDTO> registerPartner(
            @Valid @RequestBody PartnerRequestDTO request) {
        PartnerResponseDTO response = partnerService.registerPartner(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Register a new partner organization with NGO certificate credentials and uploaded file")
    public ResponseEntity<PartnerResponseDTO> registerPartnerWithCertificate(
            @Valid @RequestPart("data") PartnerRequestDTO request,
            @RequestPart(value = "certificate", required = false) MultipartFile certificateFile) {
        PartnerResponseDTO response = partnerService.registerPartner(request, certificateFile);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PatchMapping("/{id}/verification")
    @PreAuthorize("hasRole('REVIEWER')")
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Approve or reject a pending partner organization (Reviewer only)")
    public ResponseEntity<PartnerResponseDTO> verifyPartner(
            @PathVariable Long id,
            @Valid @RequestBody PartnerVerificationDTO request,
            Principal principal) {
        return ResponseEntity.ok(
                partnerService.verifyPartner(id, request, principal.getName()));
    }

    @GetMapping("/me")
    @PreAuthorize("hasRole('PARTNER')")
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Get authenticated partner organization profile")
    public ResponseEntity<PartnerResponseDTO> getMyProfile(Principal principal) {
        return ResponseEntity.ok(partnerService.getMyProfile(
                identityResolver.requirePartnerId(principal)));
    }

    @PatchMapping("/me")
    @PreAuthorize("hasRole('PARTNER')")
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Update permitted partner organization profile fields")
    public ResponseEntity<PartnerResponseDTO> updateMyProfile(
            @Valid @RequestBody PartnerUpdateDTO request,
            Principal principal) {
        return ResponseEntity.ok(partnerService.updateMyProfile(
                identityResolver.requirePartnerId(principal),
                request,
                principal.getName()));
    }

    @PostMapping(value = "/me/certificate", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasRole('PARTNER')")
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Upload or replace the partner organization's NGO certificate")
    public ResponseEntity<PartnerResponseDTO> uploadMyCertificate(
            @RequestParam(value = "certificateNumber", required = false) String certificateNumber,
            @RequestPart("certificate") MultipartFile certificateFile,
            Principal principal) {
        return ResponseEntity.ok(partnerService.uploadMyCertificate(
                identityResolver.requirePartnerId(principal),
                certificateNumber,
                certificateFile,
                principal.getName()));
    }

    @GetMapping("/me/certificate")
    @PreAuthorize("hasRole('PARTNER')")
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Download or view the authenticated partner's uploaded certificate")
    public ResponseEntity<Resource> downloadMyCertificate(Principal principal) {
        return toFileResponse(partnerService.getPartnerCertificate(
                identityResolver.requirePartnerId(principal)));
    }

    @GetMapping("/{id}/certificate")
    @PreAuthorize("hasRole('REVIEWER')")
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Download or view a partner organization's uploaded certificate (Reviewer only)")
    public ResponseEntity<Resource> downloadPartnerCertificate(@PathVariable Long id) {
        return toFileResponse(partnerService.getPartnerCertificate(id));
    }

    @GetMapping("/me/verification")
    @PreAuthorize("hasRole('PARTNER')")
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Get verification status and verification history for authenticated partner")
    public ResponseEntity<PartnerResponseDTO> getMyVerification(Principal principal) {
        return ResponseEntity.ok(partnerService.getVerificationStatus(
                identityResolver.requirePartnerId(principal)));
    }

    @PostMapping("/me/resubmit")
    @PreAuthorize("hasRole('PARTNER')")
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Resubmit a rejected organization for verification review")
    public ResponseEntity<PartnerResponseDTO> resubmitVerification(Principal principal) {
        return ResponseEntity.ok(partnerService.resubmitForVerification(
                identityResolver.requirePartnerId(principal),
                principal.getName()));
    }

    @GetMapping
    @PreAuthorize("hasRole('REVIEWER')")
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "List or filter partner organizations (Reviewer only)")
    public ResponseEntity<List<PartnerResponseDTO>> getAllPartners(
            @RequestParam(required = false) VerificationStatus status,
            @RequestParam(required = false) String search) {
        return ResponseEntity.ok(partnerService.getAllPartners(status, search));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasRole('REVIEWER')")
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Inspect a partner organization by ID (Reviewer only)")
    public ResponseEntity<PartnerResponseDTO> getPartnerById(@PathVariable Long id) {
        return ResponseEntity.ok(partnerService.getPartnerById(id));
    }

    private ResponseEntity<Resource> toFileResponse(PartnerService.CertificateResource cert) {
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(cert.contentType()))
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + cert.fileName() + "\"")
                .body(cert.resource());
    }
}
