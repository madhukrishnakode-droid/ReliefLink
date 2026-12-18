package com.relieflink.dto;

import java.math.BigDecimal;
import java.util.List;

import com.relieflink.models.VerificationStatus;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class PartnerContributionReportDTO {

	private Long organizationId;
	private String organizationName;
	private String organizationType;
	private String serviceArea;
	private VerificationStatus verificationStatus;
	private long publishedOfferCount;
	private long activeAllocationCount;
	private long verifiedDeliveryCount;
	private BigDecimal verifiedUtilizationPercentage;
	private List<UnitQuantitySummaryDTO> compatibleQuantities;
}
