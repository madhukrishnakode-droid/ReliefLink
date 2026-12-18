package com.relieflink.controllers;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import com.relieflink.dto.*;
import com.relieflink.services.*;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/partner")
@PreAuthorize("hasRole('PARTNER')")
@RequiredArgsConstructor
public class PartnerDashboardController {

    private final PartnerDashboardService service;
    private final DashboardPageService pageService;

    @GetMapping("/dashboard")
    public PartnerDashboardDTO getDashboard(
            Authentication authentication) {

        return service.getDashboard(
            authentication.getName()
        );
    }

    @GetMapping("/dashboard/offers")
    public Page<OfferDTO> getOffers(
            Authentication authentication,
            @PageableDefault(size = 10) Pageable pageable) {

        return pageService.getPartnerOffers(
            authentication.getName(),
            pageable
        );
    }

    @GetMapping("/dashboard/allocations")
    public Page<AllocationDTO> getAllocations(
            Authentication authentication,
            @PageableDefault(size = 10) Pageable pageable) {

        return pageService.getPartnerAllocations(
            authentication.getName(),
            pageable
        );
    }
}