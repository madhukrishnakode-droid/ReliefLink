package com.relieflink.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import jakarta.validation.constraints.DecimalMax;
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

	@DecimalMin(value = "-90.0", message = "Pickup latitude must be between -90 and 90.")
	@DecimalMax(value = "90.0", message = "Pickup latitude must be between -90 and 90.")
	private BigDecimal pickupLatitude;

	@DecimalMin(value = "-180.0", message = "Pickup longitude must be between -180 and 180.")
	@DecimalMax(value = "180.0", message = "Pickup longitude must be between -180 and 180.")
	private BigDecimal pickupLongitude;

	public ResourceOfferRequest(
			String resourceName,
			String category,
			BigDecimal quantity,
			String unit,
			String area,
			String description,
			LocalDateTime availableFrom,
			LocalDateTime availableUntil) {
		this.resourceName = resourceName;
		this.category = category;
		this.quantity = quantity;
		this.unit = unit;
		this.area = area;
		this.description = description;
		this.availableFrom = availableFrom;
		this.availableUntil = availableUntil;
	}
}
