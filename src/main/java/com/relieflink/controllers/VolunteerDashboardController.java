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
@RequestMapping("/api/volunteer")
@PreAuthorize("hasRole('VOLUNTEER')")
@RequiredArgsConstructor
public class VolunteerDashboardController {

    private final VolunteerDashboardService service;
    private final DashboardPageService pageService;

    @GetMapping("/dashboard")
    public VolunteerDashboardDTO getDashboard(
            Authentication authentication) {

        return service.getDashboard(
            authentication.getName()
        );
    }

    @GetMapping("/dashboard/tasks")
    public Page<DispatchDTO> getTasks(
            Authentication authentication,
            @RequestParam(required = false) String status,
            @PageableDefault(size = 10) Pageable pageable) {

        return pageService.getVolunteerTasks(
            authentication.getName(),
            status,
            pageable
        );
    }

    @GetMapping("/dashboard/assigned")
    public Page<DispatchDTO> getAssignedTasks(
            Authentication authentication,
            @PageableDefault(size = 10) Pageable pageable) {

        return pageService.getVolunteerTasks(
            authentication.getName(),
            "ASSIGNED",
            pageable
        );
    }

    @GetMapping("/dashboard/completed")
    public Page<DispatchDTO> getCompletedTasks(
            Authentication authentication,
            @PageableDefault(size = 10) Pageable pageable) {

        return pageService.getVolunteerTasks(
            authentication.getName(),
            "CONFIRMED",
            pageable
        );
    }
}