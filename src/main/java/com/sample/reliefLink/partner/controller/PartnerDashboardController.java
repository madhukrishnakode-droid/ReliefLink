package com.sample.reliefLink.partner.controller;

import com.sample.reliefLink.auth.PartnerIdentityResolver;
import com.sample.reliefLink.partner.dto.PartnerDashboardResponseDTO;
import com.sample.reliefLink.partner.service.PartnerDashboardService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.security.Principal;

@RestController
@RequestMapping("/api/partners")
@Tag(name = "Partner Dashboard", description = "Partner organization summary metrics and alerts")
public class PartnerDashboardController {

    private final PartnerDashboardService dashboardService;
    private final PartnerIdentityResolver identityResolver;

    public PartnerDashboardController(
            PartnerDashboardService dashboardService,
            PartnerIdentityResolver identityResolver) {
        this.dashboardService = dashboardService;
        this.identityResolver = identityResolver;
    }

    @GetMapping("/me/dashboard")
    @PreAuthorize("hasRole('PARTNER')")
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Get dashboard counts, recent offers, and upcoming expiration alerts")
    public ResponseEntity<PartnerDashboardResponseDTO> getDashboard(Principal principal) {
        Long partnerId = identityResolver.requirePartnerId(principal);
        return ResponseEntity.ok(dashboardService.getDashboard(partnerId));
    }
}
