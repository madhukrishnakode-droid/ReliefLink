package com.sample.reliefLink.partner.controller;


import java.security.Principal;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import com.sample.reliefLink.partner.dto.PartnerDashboardResponseDTO;
import com.sample.reliefLink.partner.service.PartnerDashboardService;

@RestController
@RequestMapping("/api/partners")
public class PartnerDashboardController {

    private final PartnerDashboardService dashboardService;

    public PartnerDashboardController(
            PartnerDashboardService dashboardService) {

        this.dashboardService = dashboardService;
    }

    @GetMapping("/me/dashboard")
    public ResponseEntity<PartnerDashboardResponseDTO>
            getDashboard(Principal principal) {

        Long partnerId = getPartnerId(principal);

        return ResponseEntity.ok(
                dashboardService.getDashboard(partnerId));
    }

    // Temporary partner identification

    private Long getPartnerId(Principal principal) {

        if (principal == null) {

            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Authentication required");
        }

        if (!principal.getName().equals("partner1")) {

            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Invalid partner account");
        }

        return 1L;
    }
}
