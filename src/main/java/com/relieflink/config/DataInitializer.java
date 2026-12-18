package com.relieflink.config;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import com.relieflink.models.CoordinatorApprovalStatus;
import com.relieflink.models.CoordinatorAreaSupport;
import com.relieflink.models.Role;
import com.relieflink.models.User;
import com.relieflink.repos.UserRepo;

import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
@Profile("dev")
public class DataInitializer implements CommandLineRunner {

	private static final int BCRYPT_MAX_PASSWORD_BYTES = 72;

	@Autowired
	private UserRepo userRepo;

	@Autowired
	private PasswordEncoder passwordEncoder;

	@Value("${app.seed.admin.name:System Administrator}")
	private String adminName;

	@Value("${app.seed.admin.email:}")
	private String adminEmail;

	@Value("${app.seed.admin.password:}")
	private String adminPassword;

	@Value("${app.seed.coordinator.name:Field Coordinator}")
	private String coordinatorName;

	@Value("${app.seed.coordinator.email:}")
	private String coordinatorEmail;

	@Value("${app.seed.coordinator.password:}")
	private String coordinatorPassword;

	@Value("${app.seed.coordinator.areas:}")
	private String coordinatorAreas;

	@Override
	public void run(String... args) {
		provisionUser(
			Role.ADMIN,
			adminName,
			"System Administrator",
			adminEmail,
			adminPassword,
			List.of(),
			"ADMIN"
		);
		List<String> parsedAreas = (coordinatorAreas == null || coordinatorAreas.isBlank())
			? List.of()
			: CoordinatorAreaSupport.normalizeAreaList(Arrays.asList(coordinatorAreas.split(",")));
		provisionUser(
			Role.COORDINATOR,
			coordinatorName,
			"Field Coordinator",
			coordinatorEmail,
			coordinatorPassword,
			parsedAreas,
			"COORDINATOR"
		);
	}

	private void provisionUser(
			Role targetRole,
			String rawName,
			String fallbackName,
			String rawEmail,
			String rawPassword,
			List<String> areas,
			String label) {
		if (rawEmail == null || rawEmail.isBlank() || rawPassword == null || rawPassword.isBlank()) {
			log.info("Skipping dev {} provisioning: email or password env variable is not set.", label);
			return;
		}

		String normalizedEmail = rawEmail.trim().toLowerCase(Locale.ROOT);
		if (userRepo.existsByEmail(normalizedEmail)) {
			log.info("Dev {} account already exists for {}; preserving existing record.", label, normalizedEmail);
			return;
		}

		if (rawPassword.length() < 8 || rawPassword.getBytes(StandardCharsets.UTF_8).length > BCRYPT_MAX_PASSWORD_BYTES) {
			log.warn("Skipping dev {} provisioning: password must be 8 to 72 bytes.", label);
			return;
		}

		User user = new User();
		user.setName(rawName == null || rawName.isBlank() ? fallbackName : rawName.trim());
		user.setEmail(normalizedEmail);
		user.setPasswordHash(passwordEncoder.encode(rawPassword));
		user.setRole(targetRole);
		user.setActive(true);
		if (targetRole == Role.COORDINATOR) {
			user.setApprovalStatus(CoordinatorApprovalStatus.APPROVED);
			if (areas != null && !areas.isEmpty()) {
				user.setAssignedAreaList(areas);
			}
		}

		userRepo.save(user);
		log.info("Provisioned dev {} account for {}.", label, normalizedEmail);
	}
}
