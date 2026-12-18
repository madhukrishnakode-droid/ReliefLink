package com.relieflink.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.relieflink.models.OfferStatus;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ResourceUtilizationDTO {

	private Long offerId;
	private Long partnerId;
	private String partnerName;
	private String resourceName;
	private String category;
	private String area;
	private String unit;
	private BigDecimal originalOfferedQuantity;
	private BigDecimal activeReservedQuantity;
	private BigDecimal verifiedDeliveredQuantity;
	private BigDecimal remainingUncommittedQuantity;
	private BigDecimal currentlyAllocatableQuantity;
	private LocalDateTime availableFrom;
	private LocalDateTime availableUntil;
	private OfferStatus status;
	private boolean currentlyAllocatable;
	private boolean expired;
	private boolean approachingExpiry;
	private BigDecimal reservationUtilizationPercentage;
	private BigDecimal verifiedUtilizationPercentage;
	private BigDecimal totalCommittedUtilizationPercentage;
	private LocalDateTime createdAt;
}
