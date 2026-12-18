package com.relieflink.dto;

import com.relieflink.enums.AvailabilityStatus;

public record VolunteerResponse(

    Long profileId,

    Long userId,

    String name,

    String email,

    String serviceArea,

    AvailabilityStatus availability,

    boolean active

) {
}