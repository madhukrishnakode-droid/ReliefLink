package com.relieflink.dto;

import java.math.BigDecimal;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class AreaReportDTO {

	private String area;
	private long totalRegisteredNeeds;
	private long eligibleVerifiedNeeds;
	private long activeOpenNeeds;
	private long urgentActiveNeeds;
	private long partiallyFulfilledNeeds;
	private long fullyFulfilledNeeds;
	private long remainingUnmetNeeds;
	private BigDecimal averageVerifiedFulfilmentPercentage;
	private BigDecimal fullyFulfilledNeedRate;
	private long verifiedDeliveryCount;
}
