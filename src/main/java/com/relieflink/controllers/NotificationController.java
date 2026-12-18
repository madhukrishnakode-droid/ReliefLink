package com.relieflink.controllers;

import java.util.List;

import org.springframework.security.core.Authentication;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import com.relieflink.dto.NotificationDTO;
import com.relieflink.services.NotificationService;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/notifications")
@PreAuthorize("isAuthenticated()")
@RequiredArgsConstructor
public class NotificationController {

    private final NotificationService service;

    @GetMapping
    public List<NotificationDTO> getNotifications(
            Authentication authentication) {

        return service.getNotifications(
            authentication.getName()
        );
    }
}