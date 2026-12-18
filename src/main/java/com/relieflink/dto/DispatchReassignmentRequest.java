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
public class DispatchReassignmentRequest {

	@NotNull(message = "Volunteer ID is required.")
	private Long volunteerId;

	@NotBlank(message = "Reassignment reason is required.")
	@Size(max = 1000, message = "Reassignment reason must not exceed 1000 characters.")
	private String reason;

	private LocalDateTime plannedPickupAt;
	private LocalDateTime plannedDeliveryAt;
}
