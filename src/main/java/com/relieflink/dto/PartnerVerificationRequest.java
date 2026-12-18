package com.relieflink.dto;

import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class PartnerVerificationRequest {

	@Size(max = 1000, message = "Verification remarks must not exceed 1000 characters.")
	private String remarks;
}
