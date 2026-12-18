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
public class AreaFulfilmentDTO {

	private String area;
	private long eligibleNeedCount;
	private long fulfilledNeedCount;
	private long partiallyFulfilledNeedCount;
	private BigDecimal averageVerifiedFulfilmentPercentage;
}
