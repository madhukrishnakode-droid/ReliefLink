package com.relieflink.dto;

import com.relieflink.enums.AvailabilityStatus;
import jakarta.validation.constraints.NotNull;

public record AvailabilityRequest(

    @NotNull(message = "Availability is required")
    AvailabilityStatus availability

) {
}