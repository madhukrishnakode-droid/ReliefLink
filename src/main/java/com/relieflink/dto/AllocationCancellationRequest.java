package com.relieflink.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class AllocationCancellationRequest {

	@NotBlank(message = "Cancellation reason is required.")
	@Size(max = 1000, message = "Cancellation reason must not exceed 1000 characters.")
	private String reason;
}
