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
public class DeliveryReviewRequest {

	@NotBlank(message = "Review remarks are required.")
	@Size(max = 1000, message = "Review remarks must not exceed 1000 characters.")
	private String reviewRemarks;
}
