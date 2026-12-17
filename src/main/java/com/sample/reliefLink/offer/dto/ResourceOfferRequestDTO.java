package com.sample.reliefLink.offer.dto;

import jakarta.validation.constraints.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.sample.reliefLink.offer.enums.ResourceCategory;

@Getter
@Setter
public class ResourceOfferRequestDTO {

    @NotNull(message = "Resource category is required")
    private ResourceCategory category;

    @NotNull(message = "Quantity is required")
    @DecimalMin(value = "0.01",
                message = "Quantity must be positive")
    @Digits(integer = 13, fraction = 2)
    private BigDecimal quantity;

    @NotBlank(message = "Unit is required")
    private String unit;

    @NotBlank(message = "Area is required")
    private String area;

    @NotNull(message = "Availability start time is required")
    private LocalDateTime availableFrom;

    @NotNull(message = "Availability end time is required")
    @Future(message = "End time must be in the future")
    private LocalDateTime availableUntil;
}