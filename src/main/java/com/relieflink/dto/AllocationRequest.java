package com.relieflink.dto;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class AllocationRequest {

	@NotNull(message = "Community need ID is required.")
	private Long needId;

	@NotNull(message = "Resource offer ID is required.")
	private Long offerId;

	@NotNull(message = "Allocated quantity is required.")
	@DecimalMin(value = "0.01", message = "Allocated quantity must be greater than zero.")
	private BigDecimal allocatedQty;

	@Size(max = 100, message = "Request ID must not exceed 100 characters.")
	private String requestId;
}
