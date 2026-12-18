package com.relieflink.dto;

import java.time.LocalDateTime;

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
public class DispatchReplanRequest {

	@NotNull(message = "Volunteer ID is required.")
	private Long volunteerId;

	@NotNull(message = "Planned pickup date and time is required.")
	private LocalDateTime plannedPickupAt;

	@NotNull(message = "Planned delivery date and time is required.")
	private LocalDateTime plannedDeliveryAt;

	@Size(max = 2000, message = "Remarks must not exceed 2000 characters.")
	private String remarks;

	@NotBlank(message = "Replan reason is required.")
	@Size(max = 1000, message = "Replan reason must not exceed 1000 characters.")
	private String reason;
}
