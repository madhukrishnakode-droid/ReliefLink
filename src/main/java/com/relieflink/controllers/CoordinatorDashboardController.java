package com.relieflink.controllers;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import com.relieflink.dto.*;
import com.relieflink.services.*;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/coordinator")
@PreAuthorize("hasRole('COORDINATOR')")
@RequiredArgsConstructor
public class CoordinatorDashboardController {

    private final CoordinatorDashboardService service;
    private final DashboardPageService pageService;

    @GetMapping("/dashboard")
    public CoordinatorDashboardDTO getDashboard() {

        return service.getDashboard();
    }

    @GetMapping("/dashboard/needs")
    public Page<NeedDTO> getNeeds(
            @RequestParam(required = false) String status,
            @PageableDefault(size = 10) Pageable pageable) {

        return pageService.getNeeds(status, pageable);
    }

    @GetMapping("/dashboard/offers")
    public Page<OfferDTO> getOffers(
            @PageableDefault(size = 10) Pageable pageable) {

        return pageService.getOffers(pageable);
    }

    @GetMapping("/dashboard/allocations")
    public Page<AllocationDTO> getAllocations(
            @PageableDefault(size = 10) Pageable pageable) {

        return pageService.getAllocations(pageable);
    }

    @GetMapping("/dashboard/overdue")
    public Page<DispatchDTO> getOverdueTasks(
            @PageableDefault(size = 10) Pageable pageable) {

        return pageService.getOverdueTasks(pageable);
    }

    @GetMapping("/dashboard/fulfilment")
    public Page<NeedDTO> getFulfilment(
            @PageableDefault(size = 10) Pageable pageable) {

        return pageService.getFulfilledNeeds(pageable);
    }
}