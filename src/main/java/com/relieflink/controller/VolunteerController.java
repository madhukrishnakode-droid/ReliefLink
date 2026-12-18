package com.relieflink.controller;

import java.security.Principal;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import com.relieflink.dto.AvailabilityRequest;
import com.relieflink.dto.VolunteerResponse;
import com.relieflink.enums.AvailabilityStatus;
import com.relieflink.service.VolunteerService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/volunteers")
@RequiredArgsConstructor
public class VolunteerController {

    private final VolunteerService volunteerService;


    // 1. Volunteer views own profile
    @GetMapping("/me")
    public ResponseEntity<VolunteerResponse> getMyProfile(
            Principal principal) {

        return ResponseEntity.ok(
            volunteerService.getMyProfile(
                principal.getName()
            )
        );
    }


    // 2. Volunteer manually updates availability
    @PatchMapping("/me/availability")
    public ResponseEntity<VolunteerResponse>
            updateAvailability(

                Principal principal,

                @Valid
                @RequestBody
                AvailabilityRequest request) {

        return ResponseEntity.ok(
            volunteerService.updateAvailability(
                principal.getName(),
                request
            )
        );
    }


    // 3. Coordinator views volunteers
    @GetMapping
    public ResponseEntity<Page<VolunteerResponse>>
            getVolunteers(

                Principal principal,

                @RequestParam(
                    defaultValue = "AVAILABLE"
                )
                AvailabilityStatus availability,

                @PageableDefault(size = 10)
                Pageable pageable) {

        return ResponseEntity.ok(
            volunteerService.getVolunteers(
                principal.getName(),
                availability,
                pageable
            )
        );
    }
}