package com.sample.login.dto;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@ToString
public class RegisterRequest {
	private String name;
	private String email;
	private String password;
	private String role;
}