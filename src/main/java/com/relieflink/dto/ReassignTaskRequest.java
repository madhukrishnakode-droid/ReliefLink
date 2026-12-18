package com.relieflink.dto;

import java.time.LocalDateTime;

import jakarta.validation.constraints.*;

public record ReassignTaskRequest(

    @NotNull(message = "New volunteer ID is required")
    @Positive
    Long volunteerId,

    @NotNull(message = "Planned time is required")
    @FutureOrPresent
    LocalDateTime plannedAt,

    @NotBlank(message = "Reassignment reason is required")
    @Size(max = 1000)
    String reason

) {
}