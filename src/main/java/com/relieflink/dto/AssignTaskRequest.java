package com.relieflink.dto;

import java.time.LocalDateTime;

import jakarta.validation.constraints.*;

public record AssignTaskRequest(

    @NotNull(message = "Allocation ID is required")
    @Positive
    Long allocationId,

    @NotNull(message = "Volunteer ID is required")
    @Positive
    Long volunteerId,

    @NotBlank(message = "Pickup location is required")
    @Size(max = 255)
    String pickupLocation,

    @NotBlank(message = "Delivery location is required")
    @Size(max = 255)
    String deliveryLocation,

    @NotNull(message = "Planned time is required")
    @FutureOrPresent
    LocalDateTime plannedAt,

    @Size(max = 1000)
    String remarks

) {
}