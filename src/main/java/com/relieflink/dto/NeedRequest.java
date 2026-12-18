package com.relieflink.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.relieflink.models.UrgencyLevel;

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
public class NeedRequest {

	@NotBlank(message = "Resource category is required.")
	@Size(max = 80, message = "Category must not exceed 80 characters.")
	private String category;

	@NotNull(message = "Required quantity is required.")
	@DecimalMin(value = "0.01", message = "Quantity must be greater than zero.")
	private BigDecimal quantity;

	@NotBlank(message = "Measurement unit is required.")
	@Size(max = 40, message = "Unit must not exceed 40 characters.")
	private String unit;

	@NotNull(message = "Urgency level is required.")
	private UrgencyLevel urgency;

	@NotBlank(message = "Approximate area is required.")
	@Size(max = 160, message = "Area must not exceed 160 characters.")
	private String area;

	@Size(max = 50, message = "Household size band must not exceed 50 characters.")
	private String householdSizeBand;

	@Size(max = 2000, message = "Description must not exceed 2000 characters.")
	private String description;

	@NotNull(message = "Validity deadline is required.")
	private LocalDateTime validUntil;
}
