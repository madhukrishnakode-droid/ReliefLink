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
public class CoordinatorResubmitRequest {

	@Size(max = 120, message = "Name must not exceed 120 characters.")
	private String name;

	@NotBlank(message = "Preferred service area is required.")
	@Size(max = 160, message = "Preferred service area must not exceed 160 characters.")
	private String preferredServiceArea;
}
