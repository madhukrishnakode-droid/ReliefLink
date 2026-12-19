package com.relieflink.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class PartnerRequest {

	@NotBlank(message = "Organization name is required.")
	@Size(max = 160, message = "Organization name must not exceed 160 characters.")
	private String name;

	@NotBlank(message = "Organization type is required.")
	@Size(max = 80, message = "Organization type must not exceed 80 characters.")
	private String type;

	@NotBlank(message = "Contact person is required.")
	@Size(max = 120, message = "Contact person must not exceed 120 characters.")
	private String contactPerson;

	@NotBlank(message = "Contact number is required.")
	@Pattern(
		regexp = "^\\+?[0-9\\s()-]{7,20}$",
		message = "Please provide a valid contact number (7 to 20 characters)."
	)
	@Size(max = 30, message = "Contact number must not exceed 30 characters.")
	private String contactNumber;

	@NotBlank(message = "Service area is required.")
	@Size(max = 160, message = "Service area must not exceed 160 characters.")
	private String serviceArea;

	@Size(max = 120, message = "Certificate number must not exceed 120 characters.")
	private String certificateNumber;

	public PartnerRequest(
			String name,
			String type,
			String contactPerson,
			String contactNumber,
			String serviceArea) {
		this.name = name;
		this.type = type;
		this.contactPerson = contactPerson;
		this.contactNumber = contactNumber;
		this.serviceArea = serviceArea;
	}
}
