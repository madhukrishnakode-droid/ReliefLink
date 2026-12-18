package com.relieflink.controllers;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import com.relieflink.dto.AuditEventDTO;
import com.relieflink.services.AuditService;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/coordinator/audit")
@PreAuthorize("hasRole('COORDINATOR')")
@RequiredArgsConstructor
public class AuditController {

    private final AuditService service;

    @GetMapping
    public Page<AuditEventDTO> getAuditEvents(
            @PageableDefault(size = 20) Pageable pageable) {

        return service.getAuditEvents(pageable);
    }
}