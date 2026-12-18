package com.sample.reliefLink.request.dto;

import com.sample.reliefLink.offer.enums.ResourceCategory;
import com.sample.reliefLink.request.enums.RequestStatus;
import com.sample.reliefLink.request.enums.RequestUrgency;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Setter
public class ResourceRequestResponseDTO {
    private Long id;
    private String title;
    private ResourceCategory category;
    private String place;
    private String disasterType;
    private RequestUrgency urgency;
    private String description;
    private BigDecimal requiredQuantity;
    private BigDecimal remainingQuantity;
    private BigDecimal fulfilledQuantity;
    private String unit;
    private LocalDateTime neededBy;
    private RequestStatus status;
    private String createdByEmail;
    private String createdByName;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
