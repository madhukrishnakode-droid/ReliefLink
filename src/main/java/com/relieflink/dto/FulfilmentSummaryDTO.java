package com.relieflink.dto;

import java.math.BigDecimal;

import com.relieflink.models.NeedStatus;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class FulfilmentSummaryDTO {

	private BigDecimal requiredQuantity;
	private BigDecimal activeReservedQuantity;
	private BigDecimal verifiedDeliveredQuantity;
	private BigDecimal remainingUnfulfilledQuantity;
	private BigDecimal remainingAllocatableQuantity;
	private NeedStatus fulfilmentStatus;
}
