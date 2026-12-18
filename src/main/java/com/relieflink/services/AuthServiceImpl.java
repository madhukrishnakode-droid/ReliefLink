package com.relieflink.services;

import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.relieflink.dto.AuthResponse;
import com.relieflink.dto.LoginRequest;
import com.relieflink.dto.RegisterRequest;
import com.relieflink.dto.UserProfileDTO;
import com.relieflink.exceptions.BadRequestException;
import com.relieflink.exceptions.ConflictException;
import com.relieflink.exceptions.ResourceNotFoundException;
import com.relieflink.models.Role;
import com.relieflink.models.User;
import com.relieflink.repos.UserRepo;
import com.relieflink.security.JwtService;

@Service
public class AuthServiceImpl implements AuthService {

	private static final int BCRYPT_MAX_PASSWORD_BYTES = 72;

	@Autowired
	private UserRepo userRepo;

	@Autowired
	private PasswordEncoder passwordEncoder;

	@Autowired
	private AuthenticationManager authenticationManager;

	@Autowired
	private JwtService jwtService;

	@Autowired
	private AuditService auditService;

	@Override
	@Transactional
	public UserProfileDTO register(RegisterRequest request) {
		String normalizedEmail = normalizeEmail(request.getEmail());
		validatePasswordByteLength(request.getPassword());
		Role role = parseRegistrableRole(request.getRole());

		if (userRepo.existsByEmail(normalizedEmail)) {
			throw new ConflictException("An account with this email already exists.");
		}

		User user = new User();
		user.setName(request.getName().trim());
		user.setEmail(normalizedEmail);
		user.setPasswordHash(passwordEncoder.encode(request.getPassword()));
		user.setRole(role);

		try {
			User saved = userRepo.saveAndFlush(user);
			auditService.recordEvent(
				saved,
				"User",
				saved.getId(),
				"USER_REGISTERED",
				"User registered with role " + saved.getRole().name() + "."
			);
			return toProfileDTO(saved);
		} catch (DataIntegrityViolationException ex) {
			throw new ConflictException("An account with this email already exists.");
		}
	}

	@Override
	public AuthResponse login(LoginRequest request) {
		String normalizedEmail = normalizeEmail(request.getEmail());
		Authentication authentication = authenticationManager.authenticate(
			new UsernamePasswordAuthenticationToken(normalizedEmail, request.getPassword())
		);

		User user = userRepo.findByEmail(normalizedEmail)
			.orElseThrow(() -> new ResourceNotFoundException("Authenticated user record not found."));

		UserDetails userDetails = (UserDetails) authentication.getPrincipal();
		String token = jwtService.generateToken(
			Map.of("userId", user.getId(), "role", user.getRole().name()),
			userDetails
		);

		return new AuthResponse(
			token,
			"Bearer",
			jwtService.getExpirationSeconds(),
			user.getId(),
			user.getName(),
			user.getEmail(),
			user.getRole(),
			user.isActive(),
			user.getAssignedAreaList()
		);
	}

	@Override
	@Transactional(readOnly = true)
	public UserProfileDTO getCurrentUser(String email) {
		String normalizedEmail = normalizeEmail(email);
		User user = userRepo.findByEmail(normalizedEmail)
			.orElseThrow(() -> new ResourceNotFoundException("User not found."));
		return toProfileDTO(user);
	}

	private String normalizeEmail(String email) {
		if (email == null) {
			throw new BadRequestException("Email is required.");
		}
		return email.trim().toLowerCase(Locale.ROOT);
	}

	private void validatePasswordByteLength(String password) {
		if (password == null || password.getBytes(StandardCharsets.UTF_8).length > BCRYPT_MAX_PASSWORD_BYTES) {
			throw new BadRequestException("Password must not exceed 72 bytes.");
		}
	}

	private Role parseRegistrableRole(String rawRole) {
		if (rawRole == null || rawRole.isBlank()) {
			throw new BadRequestException("Role is required and must be PARTNER or VOLUNTEER.");
		}
		String normalized = rawRole.trim().toUpperCase(Locale.ROOT);
		if (Role.COORDINATOR.name().equals(normalized) || Role.ADMIN.name().equals(normalized)) {
			throw new AccessDeniedException("Administrative and coordinator accounts cannot be registered publicly.");
		}
		if (Role.PARTNER.name().equals(normalized)) {
			return Role.PARTNER;
		}
		if (Role.VOLUNTEER.name().equals(normalized)) {
			return Role.VOLUNTEER;
		}
		throw new BadRequestException("Invalid role. Allowed registration roles are PARTNER and VOLUNTEER.");
	}

	private UserProfileDTO toProfileDTO(User user) {
		return new UserProfileDTO(
			user.getId(),
			user.getName(),
			user.getEmail(),
			user.getRole(),
			user.isActive(),
			user.getAssignedAreaList(),
			user.getCreatedAt()
		);
	}
}
