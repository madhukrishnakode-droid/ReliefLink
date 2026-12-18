package com.sample.reliefLink.request.controller;

import com.sample.reliefLink.auth.AppUser;
import com.sample.reliefLink.auth.PartnerIdentityResolver;
import com.sample.reliefLink.offer.enums.ResourceCategory;
import com.sample.reliefLink.request.dto.DonateResourceDTO;
import com.sample.reliefLink.request.dto.DonationDispatchDTO;
import com.sample.reliefLink.request.dto.ResourceDonationResponseDTO;
import com.sample.reliefLink.request.dto.ResourceRequestCreateDTO;
import com.sample.reliefLink.request.dto.ResourceRequestResponseDTO;
import com.sample.reliefLink.request.enums.RequestStatus;
import com.sample.reliefLink.request.service.ResourceRequestService;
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
@RequestMapping("/api/requests")
@SecurityRequirement(name = "bearerAuth")
@Tag(name = "Disaster Resource Requests & Donations", description = "Field Coordinator disaster requests, NGO resource donations, volunteer dispatch, and proof of distribution")
public class ResourceRequestController {

    private final ResourceRequestService requestService;
    private final PartnerIdentityResolver identityResolver;

    public ResourceRequestController(
            ResourceRequestService requestService,
            PartnerIdentityResolver identityResolver) {
        this.requestService = requestService;
        this.identityResolver = identityResolver;
    }

    @PostMapping
    @PreAuthorize("hasRole('COORDINATOR')")
    @Operation(summary = "Raise a new disaster resource request for an affected place (Coordinator only)")
    public ResponseEntity<ResourceRequestResponseDTO> createRequest(
            @Valid @RequestBody ResourceRequestCreateDTO dto,
            Principal principal) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(requestService.createRequest(dto, principal.getName()));
    }

    @GetMapping
    @PreAuthorize("hasRole('COORDINATOR')")
    @Operation(summary = "List all disaster resource requests with optional filters (Coordinator only)")
    public ResponseEntity<List<ResourceRequestResponseDTO>> getAllRequests(
            @RequestParam(required = false) RequestStatus status,
            @RequestParam(required = false) ResourceCategory category,
            @RequestParam(required = false) String place) {
        return ResponseEntity.ok(requestService.getAllRequests(status, category, place));
    }

    @GetMapping("/open")
    @PreAuthorize("hasAnyRole('PARTNER','COORDINATOR')")
    @Operation(summary = "List active/open disaster resource requests needing donations")
    public ResponseEntity<List<ResourceRequestResponseDTO>> getOpenRequests(
            @RequestParam(required = false) ResourceCategory category,
            @RequestParam(required = false) String place) {
        return ResponseEntity.ok(requestService.getOpenRequests(category, place));
    }

    @PatchMapping("/{id}/close")
    @PreAuthorize("hasRole('COORDINATOR')")
    @Operation(summary = "Close a resource request (Coordinator only)")
    public ResponseEntity<ResourceRequestResponseDTO> closeRequest(
            @PathVariable Long id,
            Principal principal) {
        return ResponseEntity.ok(requestService.closeRequest(id, principal.getName()));
    }

    @PostMapping("/{id}/donate")
    @PreAuthorize("hasRole('PARTNER')")
    @Operation(summary = "Donate resources from a verified partner organization toward an active request")
    public ResponseEntity<ResourceDonationResponseDTO> donateToRequest(
            @PathVariable Long id,
            @Valid @RequestBody DonateResourceDTO dto,
            Principal principal) {
        Long partnerId = identityResolver.requirePartnerId(principal);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(requestService.donateToRequest(id, partnerId, dto, principal.getName()));
    }

    @GetMapping("/donations/me")
    @PreAuthorize("hasRole('PARTNER')")
    @Operation(summary = "List donations made by the authenticated partner organization, including distribution proofs")
    public ResponseEntity<List<ResourceDonationResponseDTO>> getMyDonations(Principal principal) {
        Long partnerId = identityResolver.requirePartnerId(principal);
        return ResponseEntity.ok(requestService.getDonationsForPartner(partnerId));
    }

    @GetMapping("/donations")
    @PreAuthorize("hasRole('COORDINATOR')")
    @Operation(summary = "List all resource donations across requests (Coordinator only)")
    public ResponseEntity<List<ResourceDonationResponseDTO>> getAllDonations() {
        return ResponseEntity.ok(requestService.getAllDonations());
    }

    @GetMapping("/{id}/donations")
    @PreAuthorize("hasRole('COORDINATOR')")
    @Operation(summary = "List donations for a specific resource request (Coordinator only)")
    public ResponseEntity<List<ResourceDonationResponseDTO>> getRequestDonations(@PathVariable Long id) {
        return ResponseEntity.ok(requestService.getDonationsForRequest(id));
    }

    @PatchMapping("/donations/{donationId}/dispatch")
    @PreAuthorize("hasRole('COORDINATOR')")
    @Operation(summary = "Assign a volunteer and mark a donation as dispatched (Coordinator only)")
    public ResponseEntity<ResourceDonationResponseDTO> assignVolunteer(
            @PathVariable Long donationId,
            @Valid @RequestBody DonationDispatchDTO dto,
            Principal principal) {
        return ResponseEntity.ok(
                requestService.assignVolunteerDispatch(donationId, dto, principal.getName()));
    }

    @PostMapping(value = "/donations/{donationId}/proof", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasRole('COORDINATOR')")
    @Operation(summary = "Upload proof of distribution image once volunteer distribution is completed (Coordinator only)")
    public ResponseEntity<ResourceDonationResponseDTO> uploadProof(
            @PathVariable Long donationId,
            @RequestPart("proofImage") MultipartFile proofImage,
            @RequestParam(value = "proofNotes", required = false) String proofNotes,
            Principal principal) {
        return ResponseEntity.ok(
                requestService.uploadDistributionProof(donationId, proofImage, proofNotes, principal.getName()));
    }

    @GetMapping("/donations/{donationId}/proof-image")
    @PreAuthorize("hasAnyRole('PARTNER','COORDINATOR','REVIEWER')")
    @Operation(summary = "Fetch proof of distribution photo for a donation")
    public ResponseEntity<Resource> getProofImage(
            @PathVariable Long donationId,
            Principal principal) {
        AppUser user = identityResolver.requireUser(principal);
        ResourceRequestService.ProofImageResource proof = requestService.getProofImage(donationId, user);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(proof.contentType()))
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + proof.fileName() + "\"")
                .body(proof.resource());
    }
}
