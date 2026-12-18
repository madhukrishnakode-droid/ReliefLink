package com.relieflink.dto;

import java.math.BigDecimal;

import com.relieflink.models.OfferStatus;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ResourceContributionSummaryDTO {

	private Long offerId;
	private String resourceName;
	private String category;
	private String unit;
	private BigDecimal offeredQuantity;
	private BigDecimal activeReservedQuantity;
	private BigDecimal verifiedDeliveredQuantity;
	private BigDecimal remainingUncommittedQuantity;
	private BigDecimal currentlyAllocatableQuantity;
	private OfferStatus status;
	private boolean allocatable;
	private String availabilityNote;
}
