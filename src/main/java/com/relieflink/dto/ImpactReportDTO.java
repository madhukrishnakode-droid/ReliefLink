package com.relieflink.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ImpactReportDTO {

	private String disclaimerLabel;
	private List<SdgSection> sdgSections;
	private List<StatusCountDTO> householdSizeBandDistribution;
	private List<AreaReportDTO> areaCoverage;
	private long participatingVerifiedPartners;
	private long partnersWithVerifiedContributions;
	private long volunteersWithVerifiedDeliveries;
	private long completedCoordinationActivities;
	private ReportFilterDTO appliedFilters;
	private LocalDateTime generatedAt;

	@Getter
	@Setter
	@NoArgsConstructor
	@AllArgsConstructor
	public static class SdgSection {
		private String sdgCode;
		private String sdgTitle;
		private String description;
		private long needsSupportedCount;
		private long fullyFulfilledCount;
		private long verifiedDeliveriesCount;
		private BigDecimal fulfilmentRatePercentage;
		private List<UnitQuantitySummaryDTO> compatibleQuantities;
	}
}
