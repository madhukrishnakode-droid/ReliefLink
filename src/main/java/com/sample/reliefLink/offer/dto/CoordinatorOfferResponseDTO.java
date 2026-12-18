package com.sample.reliefLink.offer.dto;

import com.sample.reliefLink.offer.enums.OfferStatus;
import com.sample.reliefLink.offer.enums.ResourceCategory;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Setter
public class CoordinatorOfferResponseDTO {
    private Long offerId;
    private Long partnerId;
    private String partnerName;
    private String partnerServiceArea;
    private ResourceCategory category;
    private String title;
    private String description;
    private BigDecimal availableQuantity;
    private String unit;
    private String area;
    private LocalDateTime availableFrom;
    private LocalDateTime availableUntil;
    private OfferStatus status;
}
