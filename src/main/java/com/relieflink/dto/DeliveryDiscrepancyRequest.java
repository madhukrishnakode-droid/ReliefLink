package com.relieflink.dto;

import java.math.BigDecimal;

import com.relieflink.models.DeliveryDiscrepancyType;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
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
public class DeliveryDiscrepancyRequest {

	@NotNull(message = "Issue type is required.")
	private DeliveryDiscrepancyType issueType;

	@DecimalMin(value = "0.00", message = "Actual delivered quantity cannot be negative.")
	private BigDecimal actualDeliveredQty;

	@NotBlank(message = "Discrepancy remarks are required.")
	@Size(max = 1000, message = "Discrepancy remarks must not exceed 1000 characters.")
	private String remarks;
}
