package com.sample.login.service;
import java.util.Optional;
import com.sample.login.dao.UserRepo;
import com.sample.login.dto.LoginRequest;
import com.sample.login.dto.LoginResponse;
import com.sample.login.dto.RegisterRequest;
import com.sample.login.dto.RegisterResponse;
import com.sample.login.models.User;
import com.sample.login.security.JwtTokenProvider;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

@Service
public class AuthService {
	@Autowired
	private UserRepo userRepo;

	@Autowired
	private JwtTokenProvider jwtTokenProvider;

	public RegisterResponse register(RegisterRequest registerRequest) {
		Optional<User> existingUser = userRepo.findByEmail(registerRequest.getEmail());
		if (existingUser.isPresent()) {
			throw new RuntimeException("Email already registered");
		}

		User newUser = new User();
		newUser.setName(registerRequest.getName());
		newUser.setEmail(registerRequest.getEmail());
		newUser.setPassword(registerRequest.getPassword());
		newUser.setRole(registerRequest.getRole());

		userRepo.save(newUser);

		RegisterResponse response = new RegisterResponse();
		response.setId(newUser.getId());
		response.setName(newUser.getName());
		response.setEmail(newUser.getEmail());
		response.setRole(newUser.getRole());
		response.setMessage("User registered successfully");

		return response;
	}

	public LoginResponse login(LoginRequest loginRequest) {
		Optional<User> user = userRepo.findByEmail(loginRequest.getEmail());

		if (user.isEmpty()) {
			throw new RuntimeException("User not found");
		}

		User foundUser = user.get();

		if (!loginRequest.getPassword().equals(foundUser.getPassword())) {
			throw new RuntimeException("Invalid password");
		}

		String token = jwtTokenProvider.generateToken(foundUser);

		LoginResponse response = new LoginResponse();
		response.setId(foundUser.getId());
		response.setName(foundUser.getName());
		response.setEmail(foundUser.getEmail());
		response.setRole(foundUser.getRole());
		response.setToken(token);

		return response;
	}
}