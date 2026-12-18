package com.relieflink.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.relieflink.models.NeedStatus;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class FulfilmentReportDTO {

	private Long needId;
	private String category;
	private String area;
	private BigDecimal requiredQuantity;
	private String unit;
	private BigDecimal activeReservedQuantity;
	private BigDecimal verifiedDeliveredQuantity;
	private BigDecimal remainingUnfulfilledQuantity;
	private BigDecimal remainingAllocatableQuantity;
	private BigDecimal verifiedFulfilmentPercentage;
	private NeedStatus status;
	private LocalDateTime createdAt;
	private LocalDateTime verificationDate;
	private LocalDateTime mostRecentDeliveryVerificationDate;
}
