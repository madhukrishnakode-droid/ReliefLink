package com.relieflink.dto;

import java.math.BigDecimal;

import com.relieflink.enums.DispatchStatus;
import jakarta.validation.constraints.*;

public record TaskStatusRequest(

    @NotNull(message = "Status is required")
    DispatchStatus status,

    @Positive(message = "Quantity must be positive")
    @Digits(integer = 10, fraction = 2)
    BigDecimal quantity,

    @Size(max = 1000)
    String remarks

) {
}