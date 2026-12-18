package com.sample.reliefLink.request.dto;

import com.sample.reliefLink.offer.enums.ResourceCategory;
import com.sample.reliefLink.request.enums.RequestUrgency;
import jakarta.validation.constraints.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Setter
public class ResourceRequestCreateDTO {

    @NotBlank(message = "Request title is required")
    @Size(min = 3, max = 150, message = "Title must be between 3 and 150 characters")
    private String title;

    @NotNull(message = "Resource category is required")
    private ResourceCategory category;

    @NotBlank(message = "Affected place/location is required")
    @Size(min = 2, max = 150, message = "Place must be between 2 and 150 characters")
    private String place;

    @Size(max = 100, message = "Disaster type must not exceed 100 characters")
    private String disasterType;

    private RequestUrgency urgency = RequestUrgency.HIGH;

    @Size(max = 1000, message = "Description must not exceed 1000 characters")
    private String description;

    @NotNull(message = "Required quantity is required")
    @DecimalMin(value = "0.01", message = "Required quantity must be positive")
    @Digits(integer = 13, fraction = 2)
    private BigDecimal requiredQuantity;

    @NotBlank(message = "Unit is required")
    @Size(max = 50, message = "Unit must not exceed 50 characters")
    private String unit;

    private LocalDateTime neededBy;
}
