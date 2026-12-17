package com.sample.reliefLink.offer.dto;

import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.sample.reliefLink.offer.enums.ResourceCategory;
import com.sample.reliefLink.offer.enums.OfferStatus;

@Getter
@Setter
public class ResourceOfferResponseDTO {

    private Long id;

    private Long partnerId;

    private String partnerName;

    private ResourceCategory category;

    private BigDecimal quantity;

    private BigDecimal availableQuantity;

    private String unit;

    private String area;

    private LocalDateTime availableFrom;

    private LocalDateTime availableUntil;

    private OfferStatus status;

    private LocalDateTime createdAt;
}
