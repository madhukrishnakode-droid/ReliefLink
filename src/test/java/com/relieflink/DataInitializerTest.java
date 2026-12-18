package com.relieflink;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.util.ReflectionTestUtils;

import com.relieflink.config.DataInitializer;
import com.relieflink.models.Role;
import com.relieflink.models.User;
import com.relieflink.repos.AidNeedRepo;
import com.relieflink.repos.AllocationRepo;
import com.relieflink.repos.AuditEventRepo;
import com.relieflink.repos.NotificationRepo;
import com.relieflink.repos.PartnerRepo;
import com.relieflink.repos.ResourceOfferRepo;
import com.relieflink.repos.UserRepo;

@SpringBootTest
@ActiveProfiles("test")
class DataInitializerTest {

	@Autowired
	private UserRepo userRepo;

	@Autowired
	private PartnerRepo partnerRepo;

	@Autowired
	private AuditEventRepo auditEventRepo;

	@Autowired
	private NotificationRepo notificationRepo;

	@Autowired
	private AllocationRepo allocationRepo;

	@Autowired
	private AidNeedRepo aidNeedRepo;

	@Autowired
	private ResourceOfferRepo resourceOfferRepo;

	@Autowired
	private PasswordEncoder passwordEncoder;

	private DataInitializer initializer;

	@BeforeEach
	void setUp() {
		notificationRepo.deleteAllInBatch();
		allocationRepo.deleteAll();
		aidNeedRepo.deleteAll();
		resourceOfferRepo.deleteAll();
		auditEventRepo.deleteAll();
		partnerRepo.deleteAll();
		userRepo.deleteAll();

		initializer = new DataInitializer();
		ReflectionTestUtils.setField(initializer, "userRepo", userRepo);
		ReflectionTestUtils.setField(initializer, "passwordEncoder", passwordEncoder);
	}

	@Test
	void provisionsAdminAndCoordinatorWhenConfiguredAndDoesNotOverwriteExisting() {
		ReflectionTestUtils.setField(initializer, "adminName", "Platform Admin");
		ReflectionTestUtils.setField(initializer, "adminEmail", "Seed.Admin@ReliefLink.org");
		ReflectionTestUtils.setField(initializer, "adminPassword", "AdminSeed123!");
		ReflectionTestUtils.setField(initializer, "coordinatorName", "Lead Coordinator");
		ReflectionTestUtils.setField(initializer, "coordinatorEmail", "Seed.Coord@ReliefLink.org");
		ReflectionTestUtils.setField(initializer, "coordinatorPassword", "SeedPass123!");
		ReflectionTestUtils.setField(initializer, "coordinatorAreas", "North District, Central Hub");

		initializer.run();

		User createdAdmin = userRepo.findByEmail("seed.admin@relieflink.org").orElseThrow();
		assertThat(createdAdmin.getRole()).isEqualTo(Role.ADMIN);
		assertThat(createdAdmin.getName()).isEqualTo("Platform Admin");
		assertThat(createdAdmin.isActive()).isTrue();
		assertThat(passwordEncoder.matches("AdminSeed123!", createdAdmin.getPasswordHash())).isTrue();

		User created = userRepo.findByEmail("seed.coord@relieflink.org").orElseThrow();
		assertThat(created.getRole()).isEqualTo(Role.COORDINATOR);
		assertThat(created.getName()).isEqualTo("Lead Coordinator");
		assertThat(created.getAssignedAreaList()).containsExactly("North District", "Central Hub");
		assertThat(passwordEncoder.matches("SeedPass123!", created.getPasswordHash())).isTrue();

		String originalHash = created.getPasswordHash();
		String originalAdminHash = createdAdmin.getPasswordHash();
		ReflectionTestUtils.setField(initializer, "adminPassword", "DifferentAdmin999!");
		ReflectionTestUtils.setField(initializer, "coordinatorPassword", "DifferentPass999!");
		initializer.run();

		User preserved = userRepo.findByEmail("seed.coord@relieflink.org").orElseThrow();
		User preservedAdmin = userRepo.findByEmail("seed.admin@relieflink.org").orElseThrow();
		assertThat(userRepo.count()).isEqualTo(2);
		assertThat(preserved.getPasswordHash()).isEqualTo(originalHash);
		assertThat(preservedAdmin.getPasswordHash()).isEqualTo(originalAdminHash);
	}

	@Test
	void skipsProvisioningWhenCredentialsAreBlank() {
		ReflectionTestUtils.setField(initializer, "adminEmail", "");
		ReflectionTestUtils.setField(initializer, "adminPassword", "");
		ReflectionTestUtils.setField(initializer, "coordinatorEmail", "");
		ReflectionTestUtils.setField(initializer, "coordinatorPassword", "");

		initializer.run();

		assertThat(userRepo.count()).isZero();
	}
}
