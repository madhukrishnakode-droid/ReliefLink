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
public class DeliveryRequest {

	@NotNull(message = "Delivered quantity is required.")
	@DecimalMin(value = "0.01", message = "Delivered quantity must be greater than zero.")
	private BigDecimal deliveredQty;

	@Size(max = 2000, message = "Delivery remarks must not exceed 2000 characters.")
	private String remarks;
}
