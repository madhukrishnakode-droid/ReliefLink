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
public class DeliveryProofRequest {

	@Size(max = 2000, message = "Delivery remarks must not exceed 2000 characters.")
	private String remarks;

	@Size(max = 1000, message = "Acknowledgement notes must not exceed 1000 characters.")
	private String acknowledgementNotes;

	@Size(max = 500, message = "Proof reference must not exceed 500 characters.")
	private String proofUrl;
}
