package com.relieflink.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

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
public class ResourceOfferRequest {

	@NotBlank(message = "Resource name is required.")
	@Size(max = 160, message = "Resource name must not exceed 160 characters.")
	private String resourceName;

	@NotBlank(message = "Resource category is required.")
	@Size(max = 80, message = "Category must not exceed 80 characters.")
	private String category;

	@NotNull(message = "Offered quantity is required.")
	@DecimalMin(value = "0.01", message = "Quantity must be greater than zero.")
	private BigDecimal quantity;

	@NotBlank(message = "Measurement unit is required.")
	@Size(max = 40, message = "Measurement unit must not exceed 40 characters.")
	private String unit;

	@NotBlank(message = "Approximate pickup or service area is required.")
	@Size(max = 160, message = "Area must not exceed 160 characters.")
	private String area;

	@Size(max = 2000, message = "Description must not exceed 2000 characters.")
	private String description;

	@NotNull(message = "Availability start date and time is required.")
	private LocalDateTime availableFrom;

	@NotNull(message = "Availability deadline is required.")
	private LocalDateTime availableUntil;
}
