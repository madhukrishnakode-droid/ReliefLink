package com.relieflink.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ReportOverviewDTO {

	private long totalRegisteredNeeds;
	private long eligibleVerifiedNeeds;
	private long activeOpenNeeds;
	private long partiallyFulfilledNeeds;
	private long fullyFulfilledNeeds;
	private long expiredNeeds;
	private BigDecimal averageVerifiedNeedFulfilmentPercentage;
	private BigDecimal fullyFulfilledNeedRate;

	private long resourceOfferCount;
	private long currentlyAvailableOfferCount;
	private long allocationCount;
	private long activeAllocationCount;

	private long reportedDeliveryCount;
	private long verifiedDeliveryCount;
	private long pendingDeliveryVerificationCount;
	private long onTimeDeliveryCount;
	private long evaluatedDeadlineDeliveryCount;
	private BigDecimal onTimeDeliveryRate;

	private long participatingPartnerCount;
	private long participatingVolunteerCount;

	private String dateBasisSummary;
	private ReportFilterDTO appliedFilters;
	private LocalDateTime generatedAt;
}
