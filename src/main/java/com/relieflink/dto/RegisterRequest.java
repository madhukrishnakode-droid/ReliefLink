package com.relieflink.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class RegisterRequest {

	@NotBlank(message = "Name is required.")
	@Size(max = 120, message = "Name must not exceed 120 characters.")
	private String name;

	@NotBlank(message = "Email is required.")
	@Email(message = "Please provide a valid email address.")
	@Size(max = 180, message = "Email must not exceed 180 characters.")
	private String email;

	@NotBlank(message = "Password is required.")
	@Size(min = 8, max = 72, message = "Password must be between 8 and 72 characters.")
	private String password;

	@NotBlank(message = "Role is required.")
	private String role;

	@Size(max = 160, message = "Preferred service area must not exceed 160 characters.")
	private String preferredServiceArea;

	public RegisterRequest(String name, String email, String password, String role) {
		this.name = name;
		setEmail(email);
		this.password = password;
		this.role = role;
	}

	public RegisterRequest(
			String name,
			String email,
			String password,
			String role,
			String preferredServiceArea) {
		this.name = name;
		setEmail(email);
		this.password = password;
		this.role = role;
		this.preferredServiceArea = preferredServiceArea;
	}

	public void setEmail(String email) {
		this.email = email == null ? null : email.trim();
	}
}
