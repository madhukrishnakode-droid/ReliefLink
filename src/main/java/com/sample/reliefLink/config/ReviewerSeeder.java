package com.sample.reliefLink.config;

import com.sample.reliefLink.auth.AppUser;
import com.sample.reliefLink.auth.AppUserRepository;
import com.sample.reliefLink.auth.Role;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class ReviewerSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(ReviewerSeeder.class);

    private final AppUserRepository appUserRepository;
    private final PasswordEncoder passwordEncoder;
    private final String reviewerEmail;
    private final String reviewerPassword;
    private final String reviewerName;
    private final String coordinatorEmail;
    private final String coordinatorPassword;
    private final String coordinatorName;

    public ReviewerSeeder(
            AppUserRepository appUserRepository,
            PasswordEncoder passwordEncoder,
            @Value("${app.reviewer.email:}") String reviewerEmail,
            @Value("${app.reviewer.password:}") String reviewerPassword,
            @Value("${app.reviewer.name:Platform Reviewer}") String reviewerName,
            @Value("${app.coordinator.email:}") String coordinatorEmail,
            @Value("${app.coordinator.password:}") String coordinatorPassword,
            @Value("${app.coordinator.name:Field Coordinator}") String coordinatorName) {
        this.appUserRepository = appUserRepository;
        this.passwordEncoder = passwordEncoder;
        this.reviewerEmail = reviewerEmail;
        this.reviewerPassword = reviewerPassword;
        this.reviewerName = reviewerName;
        this.coordinatorEmail = coordinatorEmail;
        this.coordinatorPassword = coordinatorPassword;
        this.coordinatorName = coordinatorName;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        seedAccountIfConfigured(reviewerEmail, reviewerPassword, reviewerName, Role.REVIEWER);
        seedAccountIfConfigured(coordinatorEmail, coordinatorPassword, coordinatorName, Role.COORDINATOR);
    }

    private void seedAccountIfConfigured(String email, String password, String name, Role role) {
        if (email == null || email.isBlank() || password == null || password.isBlank()) {
            return;
        }
        String normalizedEmail = email.trim().toLowerCase();
        if (appUserRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            return;
        }
        AppUser user = new AppUser();
        user.setName(name != null && !name.isBlank() ? name.trim() : role.name());
        user.setEmail(normalizedEmail);
        user.setPasswordHash(passwordEncoder.encode(password));
        user.setRole(role);
        user.setEnabled(true);
        appUserRepository.save(user);
        log.info("Provisioned {} account for {}", role, normalizedEmail);
    }
}
