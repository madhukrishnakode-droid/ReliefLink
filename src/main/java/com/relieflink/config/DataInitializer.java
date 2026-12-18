package com.relieflink.config;

import java.nio.charset.StandardCharsets;
import java.util.Locale;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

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

	@Value("${app.seed.coordinator.name:Field Coordinator}")
	private String coordinatorName;

	@Value("${app.seed.coordinator.email:}")
	private String coordinatorEmail;

	@Value("${app.seed.coordinator.password:}")
	private String coordinatorPassword;

	@Override
	public void run(String... args) {
		if (coordinatorEmail == null || coordinatorEmail.isBlank()
				|| coordinatorPassword == null || coordinatorPassword.isBlank()) {
			log.info("Skipping dev coordinator provisioning: COORDINATOR_EMAIL or COORDINATOR_PASSWORD is not set.");
			return;
		}

		String normalizedEmail = coordinatorEmail.trim().toLowerCase(Locale.ROOT);
		if (userRepo.existsByEmail(normalizedEmail)) {
			log.info("Dev coordinator account already exists for {}; preserving existing record.", normalizedEmail);
			return;
		}

		if (coordinatorPassword.length() < 8
				|| coordinatorPassword.getBytes(StandardCharsets.UTF_8).length > BCRYPT_MAX_PASSWORD_BYTES) {
			log.warn("Skipping dev coordinator provisioning: COORDINATOR_PASSWORD must be 8 to 72 bytes.");
			return;
		}

		User coordinator = new User();
		coordinator.setName(coordinatorName == null || coordinatorName.isBlank()
			? "Field Coordinator"
			: coordinatorName.trim());
		coordinator.setEmail(normalizedEmail);
		coordinator.setPasswordHash(passwordEncoder.encode(coordinatorPassword));
		coordinator.setRole(Role.COORDINATOR);

		userRepo.save(coordinator);
		log.info("Provisioned dev coordinator account for {}.", normalizedEmail);
	}
}
