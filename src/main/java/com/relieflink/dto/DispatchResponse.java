package com.relieflink.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.relieflink.enums.DispatchStatus;

public record DispatchResponse(

    Long dispatchId,

    Long allocationId,

    Long volunteerId,

    String volunteerName,

    Long assignedById,

    String assignedByName,

    String resourceName,

    BigDecimal allocatedQuantity,

    String unit,

    String pickupLocation,

    String deliveryLocation,

    LocalDateTime plannedAt,

    LocalDateTime assignedAt,

    LocalDateTime acceptedAt,

    LocalDateTime pickedUpAt,

    LocalDateTime deliveredAt,

    BigDecimal pickupQuantity,

    BigDecimal deliveredQuantity,

    DispatchStatus status,

    String remarks

) {
}