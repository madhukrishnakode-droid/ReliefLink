package com.relieflink.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class AcknowledgementCodeRequest {

	@NotBlank(message = "Acknowledgement code is required.")
	@Pattern(regexp = "^\\d{6}$", message = "Acknowledgement code must be a 6-digit numeric code.")
	private String acknowledgementCode;
}
