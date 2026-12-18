package com.relieflink.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class LoginRequest {

	@NotBlank(message = "Email is required.")
	@Email(message = "Please provide a valid email address.")
	private String email;

	@NotBlank(message = "Password is required.")
	private String password;

	public LoginRequest(String email, String password) {
		setEmail(email);
		this.password = password;
	}

	public void setEmail(String email) {
		this.email = email == null ? null : email.trim();
	}
}
