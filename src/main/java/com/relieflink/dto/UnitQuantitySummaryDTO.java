package com.relieflink.dto;

import java.math.BigDecimal;

import com.fasterxml.jackson.annotation.JsonInclude;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class UnitQuantitySummaryDTO {

	private String category;
	private String unit;
	private BigDecimal requiredQuantity;
	private BigDecimal offeredQuantity;
	private BigDecimal activeReservedQuantity;
	private BigDecimal verifiedDeliveredQuantity;
	private BigDecimal remainingQuantity;
}
