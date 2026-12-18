package com.sample.reliefLink.offer.dto;

import com.sample.reliefLink.offer.enums.ResourceCategory;
import jakarta.validation.constraints.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Setter
public class ResourceOfferRequestDTO {

    @NotNull(message = "Resource category is required")
    private ResourceCategory category;

    @Size(max = 150, message = "Resource title must not exceed 150 characters")
    private String title;

    @Size(max = 1000, message = "Description must not exceed 1000 characters")
    private String description;

    @NotNull(message = "Quantity is required")
    @DecimalMin(value = "0.01", message = "Quantity must be positive")
    @Digits(integer = 13, fraction = 2)
    private BigDecimal quantity;

    @NotBlank(message = "Unit is required")
    @Size(max = 50, message = "Unit must not exceed 50 characters")
    private String unit;

    @NotBlank(message = "Area is required")
    @Size(max = 150, message = "Area must not exceed 150 characters")
    private String area;

    @NotNull(message = "Availability start time is required")
    private LocalDateTime availableFrom;

    @NotNull(message = "Availability end time is required")
    @Future(message = "End time must be in the future")
    private LocalDateTime availableUntil;
}
