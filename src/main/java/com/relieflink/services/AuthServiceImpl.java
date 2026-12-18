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
import com.relieflink.dto.CoordinatorResubmitRequest;
import com.relieflink.dto.LoginRequest;
import com.relieflink.dto.RegisterRequest;
import com.relieflink.dto.UserProfileDTO;
import com.relieflink.exceptions.BadRequestException;
import com.relieflink.exceptions.ConflictException;
import com.relieflink.exceptions.ResourceNotFoundException;
import com.relieflink.models.CoordinatorApprovalStatus;
import com.relieflink.models.NotificationSeverity;
import com.relieflink.models.NotificationType;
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

	@Autowired
	private NotificationService notificationService;

	@Autowired
	private NotificationRecipientService recipientService;

	@Override
	@Transactional
	public UserProfileDTO register(RegisterRequest request) {
		String normalizedEmail = normalizeEmail(request.getEmail());
		validatePasswordByteLength(request.getPassword());
		Role role = parseRegistrableRole(request.getRole());

		String preferredArea = null;
		if (role == Role.COORDINATOR) {
			preferredArea = normalizePreferredArea(request.getPreferredServiceArea());
		}

		if (userRepo.existsByEmail(normalizedEmail)) {
			throw new ConflictException("An account with this email already exists.");
		}

		User user = new User();
		user.setName(request.getName().trim());
		user.setEmail(normalizedEmail);
		user.setPasswordHash(passwordEncoder.encode(request.getPassword()));
		user.setRole(role);
		user.setActive(true);
		if (role == Role.COORDINATOR) {
			user.setApprovalStatus(CoordinatorApprovalStatus.PENDING);
			user.setRequestedArea(preferredArea);
		}

		try {
			User saved = userRepo.saveAndFlush(user);
			if (role == Role.COORDINATOR) {
				auditService.recordEvent(
					saved,
					"User",
					saved.getId(),
					"COORDINATOR_REGISTERED",
					"Field Coordinator '" + saved.getName() + "' registered requesting preferred service area '"
						+ preferredArea + "' (pending administrator approval)."
				);
				notificationService.notifyUsers(
					recipientService.getAllAdmins(),
					NotificationType.COORDINATOR_REGISTERED,
					NotificationSeverity.INFO,
					"New Field Coordinator registration",
					"'" + saved.getName() + "' (" + saved.getEmail()
						+ ") requested Field Coordinator access for preferred area '" + preferredArea + "'.",
					"User",
					saved.getId(),
					"COORDINATOR_REGISTERED:" + saved.getId() + ":1"
				);
			} else {
				auditService.recordEvent(
					saved,
					"User",
					saved.getId(),
					"USER_REGISTERED",
					"User registered with role " + saved.getRole().name() + "."
				);
			}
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
			user.getAssignedAreaList(),
			user.resolveCoordinatorApprovalStatus(),
			user.getRequestedArea(),
			user.getApprovalRemarks(),
			user.getReviewedAt()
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

	@Override
	@Transactional
	public UserProfileDTO resubmitCoordinatorRegistration(String email, CoordinatorResubmitRequest request) {
		if (request == null) {
			throw new BadRequestException("Resubmission details are required.");
		}
		String normalizedEmail = normalizeEmail(email);
		User user = userRepo.findByEmail(normalizedEmail)
			.orElseThrow(() -> new ResourceNotFoundException("User not found."));
		User locked = userRepo.findByIdForUpdate(user.getId())
			.orElseThrow(() -> new ResourceNotFoundException("User not found."));
		if (locked.getRole() != Role.COORDINATOR) {
			throw new AccessDeniedException("Only Field Coordinator accounts can resubmit coordinator registration.");
		}
		if (locked.resolveCoordinatorApprovalStatus() != CoordinatorApprovalStatus.REJECTED) {
			throw new ConflictException("Only rejected Field Coordinator registrations can be resubmitted.");
		}

		String preferredArea = normalizePreferredArea(request.getPreferredServiceArea());
		if (request.getName() != null && !request.getName().isBlank()) {
			locked.setName(request.getName().trim());
		}
		locked.setRequestedArea(preferredArea);
		locked.setApprovalStatus(CoordinatorApprovalStatus.PENDING);
		locked.setApprovalRemarks(null);
		locked.setReviewedById(null);
		locked.setReviewedByName(null);
		locked.setReviewedAt(null);
		locked.setAssignedAreaList(java.util.List.of());

		User saved = userRepo.saveAndFlush(locked);
		auditService.recordEvent(
			saved,
			"User",
			saved.getId(),
			"COORDINATOR_RESUBMITTED",
			"Field Coordinator '" + saved.getName()
				+ "' resubmitted registration requesting preferred service area '" + preferredArea + "'."
		);
		notificationService.notifyUsers(
			recipientService.getAllAdmins(),
			NotificationType.COORDINATOR_RESUBMITTED,
			NotificationSeverity.INFO,
			"Field Coordinator registration resubmitted",
			"'" + saved.getName() + "' (" + saved.getEmail()
				+ ") resubmitted their Field Coordinator request for preferred area '" + preferredArea + "'.",
			"User",
			saved.getId(),
			"COORDINATOR_RESUBMITTED:" + saved.getId() + ":" + System.nanoTime()
		);
		return toProfileDTO(saved);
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

	private String normalizePreferredArea(String rawArea) {
		if (rawArea == null) {
			throw new BadRequestException("Preferred service area is required for Field Coordinator registration.");
		}
		String cleaned = rawArea.replace('\r', ' ').replace('\n', ' ').trim();
		if (cleaned.isEmpty()) {
			throw new BadRequestException("Preferred service area is required for Field Coordinator registration.");
		}
		if (cleaned.length() > 160) {
			throw new BadRequestException("Preferred service area must not exceed 160 characters.");
		}
		return cleaned;
	}

	private Role parseRegistrableRole(String rawRole) {
		if (rawRole == null || rawRole.isBlank()) {
			throw new BadRequestException("Role is required and must be COORDINATOR, PARTNER, or VOLUNTEER.");
		}
		String normalized = rawRole.trim().toUpperCase(Locale.ROOT);
		if (Role.ADMIN.name().equals(normalized)) {
			throw new AccessDeniedException("Administrative accounts cannot be registered publicly.");
		}
		if (Role.COORDINATOR.name().equals(normalized)) {
			return Role.COORDINATOR;
		}
		if (Role.PARTNER.name().equals(normalized)) {
			return Role.PARTNER;
		}
		if (Role.VOLUNTEER.name().equals(normalized)) {
			return Role.VOLUNTEER;
		}
		throw new BadRequestException("Invalid role. Allowed registration roles are COORDINATOR, PARTNER, and VOLUNTEER.");
	}

	private UserProfileDTO toProfileDTO(User user) {
		return new UserProfileDTO(
			user.getId(),
			user.getName(),
			user.getEmail(),
			user.getRole(),
			user.isActive(),
			user.getAssignedAreaList(),
			user.resolveCoordinatorApprovalStatus(),
			user.getRequestedArea(),
			user.getApprovalRemarks(),
			user.getReviewedAt(),
			user.getCreatedAt()
		);
	}
}
