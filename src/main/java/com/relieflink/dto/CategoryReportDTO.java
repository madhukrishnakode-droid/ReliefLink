package com.relieflink.dto;

import java.math.BigDecimal;
import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class CategoryReportDTO {

	private String category;
	private long totalRegisteredNeeds;
	private long eligibleVerifiedNeeds;
	private long activeOpenNeeds;
	private long partiallyFulfilledNeeds;
	private long fullyFulfilledNeeds;
	private long expiredVerifiedNeeds;
	private BigDecimal averageVerifiedFulfilmentPercentage;
	private BigDecimal fullyFulfilledNeedRate;
	private long verifiedDeliveryCount;
	private List<UnitQuantitySummaryDTO> unitSummaries;
}
