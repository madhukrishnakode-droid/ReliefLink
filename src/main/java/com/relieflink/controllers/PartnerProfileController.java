package com.relieflink.controllers;

import java.util.Map;

import jakarta.validation.Valid;

import org.springframework.http.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import com.relieflink.dto.PartnerRequest;
import com.relieflink.services.PartnerProfileService;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/partners")
@RequiredArgsConstructor
public class PartnerProfileController {

    private final PartnerProfileService service;

    @PostMapping
    @PreAuthorize("hasRole('PARTNER')")
    public ResponseEntity<?> register(
            Authentication authentication,
            @Valid @RequestBody PartnerRequest request) {

        Long id = service.registerPartner(
            authentication.getName(),
            request
        );

        return ResponseEntity.status(201).body(
            Map.of(
                "id", id,
                "status", "PENDING",
                "message", "Partner registration successful"
            )
        );
    }
}