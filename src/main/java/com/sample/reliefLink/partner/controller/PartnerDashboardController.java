package com.sample.reliefLink.partner.controller;


import java.security.Principal;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import com.sample.reliefLink.partner.dto.PartnerDashboardResponseDTO;
import com.sample.reliefLink.partner.service.PartnerDashboardService;
import com.sample.reliefLink.auth.PartnerIdentityResolver;

@RestController
@RequestMapping("/api/partners")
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
    public ResponseEntity<PartnerDashboardResponseDTO>
            getDashboard(Principal principal) {

        Long partnerId = identityResolver.requirePartnerId(principal);

        return ResponseEntity.ok(
                dashboardService.getDashboard(partnerId));
    }

}
