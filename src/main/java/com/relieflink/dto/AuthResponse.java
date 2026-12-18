package com.relieflink.dto;

import com.relieflink.models.Role;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class AuthResponse {

	private String token;
	private String tokenType;
	private long expiresIn;
	private Long userId;
	private String name;
	private String email;
	private Role role;
}
