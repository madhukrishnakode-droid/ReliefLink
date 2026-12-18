package com.relieflink.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.relieflink.dto.AvailabilityRequest;
import com.relieflink.dto.VolunteerResponse;
import com.relieflink.entity.User;
import com.relieflink.entity.VolunteerProfile;
import com.relieflink.enums.AvailabilityStatus;
import com.relieflink.enums.Role;
import com.relieflink.exception.BusinessException;
import com.relieflink.exception.ResourceNotFoundException;
import com.relieflink.repository.UserRepository;
import com.relieflink.repository.VolunteerProfileRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class VolunteerService {

    private final UserRepository userRepository;

    private final VolunteerProfileRepository
            volunteerProfileRepository;

    // Get authenticated user
    public User getActiveUser(String email) {

        User user = userRepository.findByEmail(email)
                .orElseThrow(() ->
                    new ResourceNotFoundException(
                        "User not found"
                    )
                );

        if (!user.isActive()) {
            throw new BusinessException(
                "User account is inactive",
                HttpStatus.FORBIDDEN
            );
        }

        return user;
    }

    // Check user role
    public User requireRole(String email, Role role) {

        User user = getActiveUser(email);

        if (user.getRole() != role) {
            throw new BusinessException(
                "You do not have permission",
                HttpStatus.FORBIDDEN
            );
        }

        return user;
    }

    // Get volunteer profile
    public VolunteerProfile findProfile(Long userId) {

        return volunteerProfileRepository
                .findByUserId(userId)
                .orElseThrow(() ->
                    new ResourceNotFoundException(
                        "Volunteer profile not found"
                    )
                );
    }

    // View own profile
    public VolunteerResponse getMyProfile(String email) {

        User user = requireRole(email, Role.VOLUNTEER);

        return toResponse(findProfile(user.getId()));
    }

    // Manually update availability
    @Transactional
    public VolunteerResponse updateAvailability(
            String email,
            AvailabilityRequest request) {

        User user = requireRole(email, Role.VOLUNTEER);

        VolunteerProfile profile =
                findProfile(user.getId());

        profile.setAvailability(request.availability());

        volunteerProfileRepository.save(profile);

        return toResponse(profile);
    }

    // Coordinator views volunteers by availability
    public Page<VolunteerResponse> getVolunteers(
            String email,
            AvailabilityStatus availability,
            Pageable pageable) {

        requireRole(email, Role.COORDINATOR);

        return volunteerProfileRepository
                .findByAvailabilityAndUserActiveTrue(
                    availability,
                    pageable
                )
                .map(this::toResponse);
    }

    // Check whether selected volunteer is available
    public User getAvailableVolunteer(Long userId) {

        VolunteerProfile profile = findProfile(userId);

        User user = profile.getUser();

        if (!user.isActive()
                || user.getRole() != Role.VOLUNTEER) {

            throw new BusinessException(
                "Selected user is not an active volunteer",
                HttpStatus.UNPROCESSABLE_ENTITY
            );
        }

        if (profile.getAvailability()
                != AvailabilityStatus.AVAILABLE) {

            throw new BusinessException(
                "Selected volunteer is not available"
            );
        }

        return user;
    }

    // Convert entity into response DTO
    private VolunteerResponse toResponse(
            VolunteerProfile profile) {

        User user = profile.getUser();

        return new VolunteerResponse(
            profile.getId(),
            user.getId(),
            user.getName(),
            user.getEmail(),
            profile.getServiceArea(),
            profile.getAvailability(),
            user.isActive()
        );
    }
}