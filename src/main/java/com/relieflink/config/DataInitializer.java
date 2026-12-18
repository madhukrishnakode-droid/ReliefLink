package com.relieflink.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.relieflink.models.*;
import com.relieflink.repos.*;

import lombok.RequiredArgsConstructor;

@Configuration
@Profile("dev")
@RequiredArgsConstructor
public class DataInitializer implements CommandLineRunner {

    private final UserRepo userRepo;

    private final PartnerRepo partnerRepo;

    private final PasswordEncoder passwordEncoder;

    @Value("${DEMO_PASSWORD}")
    private String demoPassword;

    @Override
    public void run(String... args) {

        createUser(
            "Field Coordinator",
            "coordinator@relieflink.test",
            "COORDINATOR"
        );

        User partner = createUser(
            "Relief Foundation",
            "partner@relieflink.test",
            "PARTNER"
        );

        createUser(
            "Volunteer",
            "volunteer@relieflink.test",
            "VOLUNTEER"
        );

        if (partnerRepo.findByUserEmail(
                partner.getEmail()).isEmpty()) {

            PartnerOrganization organization =
                new PartnerOrganization();

            organization.setUser(partner);
            organization.setName("Relief Foundation");
            organization.setType("NGO");
            organization.setContactPerson("Test Partner");
            organization.setServiceArea("Vijayawada");
            organization.setVerificationStatus("VERIFIED");

            partnerRepo.save(organization);
        }
    }

    private User createUser(
            String name,
            String email,
            String role) {

        return userRepo.findByEmail(email)
            .orElseGet(() -> {

                User user = new User();

                user.setName(name);
                user.setEmail(email);

                user.setPasswordHash(
                    passwordEncoder.encode(demoPassword)
                );

                user.setRole(role);

                return userRepo.save(user);
            });
    }
}