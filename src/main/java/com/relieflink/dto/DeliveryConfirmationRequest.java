package com.relieflink.dto;

import java.math.BigDecimal;

import jakarta.validation.constraints.*;

public record DeliveryConfirmationRequest(

    @NotNull(message = "Received quantity is required")
    @PositiveOrZero(message = "Quantity cannot be negative")
    @Digits(integer = 10, fraction = 2)
    BigDecimal receivedQuantity,

    @NotBlank(message = "Acknowledgement notes are required")
    @Size(max = 1000)
    String acknowledgementNotes

) {
}