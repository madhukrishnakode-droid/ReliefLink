package com.relieflink.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.relieflink.models.OfferStatus;
import com.relieflink.models.VerificationStatus;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class MatchingOfferDTO {

	private Long id;
	private Long partnerId;
	private String partnerName;
	private VerificationStatus partnerVerificationStatus;
	private String resourceName;
	private String category;
	private BigDecimal offeredQuantity;
	private String unit;
	private String area;
	private boolean sameArea;
	private String description;
	private LocalDateTime availableFrom;
	private LocalDateTime availableUntil;
	private OfferStatus status;
	private BigDecimal activeReservedQuantity;
	private BigDecimal verifiedDeliveredQuantity;
	private BigDecimal remainingAllocatableQuantity;
	private BigDecimal maxAllocatableQuantity;
	private boolean fullNeedCoverage;
	private LocalDateTime createdAt;
}
