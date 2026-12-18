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
public class DeliveryRejectionRequest {

	@NotBlank(message = "Rejection reason is required.")
	@Size(max = 1000, message = "Rejection reason must not exceed 1000 characters.")
	private String reason;
}
