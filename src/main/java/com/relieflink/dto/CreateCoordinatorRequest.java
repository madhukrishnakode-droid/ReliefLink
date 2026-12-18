package com.relieflink.dto;

import java.util.List;

import jakarta.validation.constraints.Email;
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
public class CreateCoordinatorRequest {

	@NotBlank(message = "Coordinator name is required.")
	@Size(max = 120, message = "Name must not exceed 120 characters.")
	private String name;

	@NotBlank(message = "Coordinator email is required.")
	@Email(message = "Email must be valid.")
	@Size(max = 180, message = "Email must not exceed 180 characters.")
	private String email;

	@NotBlank(message = "Initial password is required.")
	@Size(min = 8, max = 72, message = "Password must be between 8 and 72 characters.")
	private String password;

	private List<String> assignedAreas;
}
