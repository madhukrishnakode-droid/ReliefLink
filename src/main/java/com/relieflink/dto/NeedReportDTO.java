package com.relieflink.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.relieflink.models.NeedStatus;
import com.relieflink.models.UrgencyLevel;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class NeedReportDTO {

	private Long needId;
	private String category;
	private BigDecimal requiredQuantity;
	private String unit;
	private UrgencyLevel urgency;
	private String area;
	private String householdSizeBand;
	private LocalDateTime createdAt;
	private LocalDateTime verifiedAt;
	private LocalDateTime validUntil;
	private NeedStatus status;
	private BigDecimal activeReservedQuantity;
	private BigDecimal verifiedDeliveredQuantity;
	private BigDecimal remainingUnfulfilledQuantity;
	private BigDecimal remainingAllocatableQuantity;
	private BigDecimal verifiedFulfilmentPercentage;
}
