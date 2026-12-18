package com.relieflink.repository;

import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import com.relieflink.entity.VolunteerProfile;
import com.relieflink.enums.AvailabilityStatus;

public interface VolunteerProfileRepository
        extends JpaRepository<VolunteerProfile, Long> {

    Optional<VolunteerProfile> findByUserId(Long userId);

    Page<VolunteerProfile>
        findByAvailabilityAndUserActiveTrue(
            AvailabilityStatus availability,
            Pageable pageable
        );

}