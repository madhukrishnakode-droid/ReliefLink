package com.sample.login.dto;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@ToString
public class RegisterResponse {
	private int id;
	private String name;
	private String email;
	private String role;
	private String message;
}