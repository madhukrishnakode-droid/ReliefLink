package com.sample.login.controllers;
import com.sample.login.dto.LoginRequest;
import com.sample.login.dto.LoginResponse;
import com.sample.login.dto.RegisterRequest;
import com.sample.login.dto.RegisterResponse;
import com.sample.login.service.AuthService;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
	@Autowired
	private AuthService authService;

	@PostMapping("/register")
	public ResponseEntity<?> register(@RequestBody RegisterRequest registerRequest) {
		try {
			if (registerRequest.getName() == null || registerRequest.getName().isEmpty()) {
				return ResponseEntity.badRequest().body("Name is required");
			}
			if (registerRequest.getEmail() == null || registerRequest.getEmail().isEmpty()) {
				return ResponseEntity.badRequest().body("Email is required");
			}
			if (registerRequest.getPassword() == null || registerRequest.getPassword().isEmpty()) {
				return ResponseEntity.badRequest().body("Password is required");
			}
			if (registerRequest.getRole() == null || registerRequest.getRole().isEmpty()) {
				return ResponseEntity.badRequest().body("Role is required");
			}

			RegisterResponse response = authService.register(registerRequest);
			return ResponseEntity.status(HttpStatus.CREATED).body(response);
		} catch (RuntimeException e) {
			return ResponseEntity.badRequest().body(e.getMessage());
		}
	}

	@PostMapping("/login")
	public ResponseEntity<?> login(@RequestBody LoginRequest loginRequest) {
		try {
			if (loginRequest.getEmail() == null || loginRequest.getEmail().isEmpty()) {
				return ResponseEntity.badRequest().body("Email is required");
			}
			if (loginRequest.getPassword() == null || loginRequest.getPassword().isEmpty()) {
				return ResponseEntity.badRequest().body("Password is required");
			}

			LoginResponse response = authService.login(loginRequest);
			return ResponseEntity.ok(response);
		} catch (RuntimeException e) {
			return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(e.getMessage());
		}
	}
}