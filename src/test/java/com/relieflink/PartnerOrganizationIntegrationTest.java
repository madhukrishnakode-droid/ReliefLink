package com.relieflink;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.relieflink.models.AuditEvent;
import com.relieflink.models.PartnerOrganization;
import com.relieflink.models.Role;
import com.relieflink.models.User;
import com.relieflink.models.VerificationStatus;
import com.relieflink.repos.AidNeedRepo;
import com.relieflink.repos.AllocationRepo;
import com.relieflink.repos.AuditEventRepo;
import com.relieflink.repos.DeliveryProofRepo;
import com.relieflink.repos.DispatchTaskRepo;
import com.relieflink.repos.NotificationRepo;
import com.relieflink.repos.PartnerRepo;
import com.relieflink.repos.ResourceOfferRepo;
import com.relieflink.repos.UserRepo;
import com.relieflink.services.PartnerVerificationService;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class PartnerOrganizationIntegrationTest {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private UserRepo userRepo;

	@Autowired
	private PartnerRepo partnerRepo;

	@Autowired
	private AuditEventRepo auditEventRepo;

	@Autowired
	private NotificationRepo notificationRepo;

	@Autowired
	private DeliveryProofRepo deliveryProofRepo;

	@Autowired
	private DispatchTaskRepo dispatchTaskRepo;

	@Autowired
	private AllocationRepo allocationRepo;

	@Autowired
	private AidNeedRepo aidNeedRepo;

	@Autowired
	private ResourceOfferRepo resourceOfferRepo;

	@Autowired
	private PasswordEncoder passwordEncoder;

	@Autowired
	private PartnerVerificationService partnerVerificationService;

	private final ObjectMapper objectMapper = new ObjectMapper();

	private String adminToken;
	private String coordToken;
	private String partnerToken;
	private String secondPartnerToken;
	private String volunteerToken;

	@BeforeEach
	void setUp() throws Exception {
		notificationRepo.deleteAllInBatch();
		deliveryProofRepo.deleteAll();
		dispatchTaskRepo.deleteAll();
		allocationRepo.deleteAll();
		aidNeedRepo.deleteAll();
		resourceOfferRepo.deleteAll();
		auditEventRepo.deleteAll();
		partnerRepo.deleteAll();
		userRepo.deleteAll();

		createUser("Platform Admin", "admin@relieflink.org", "AdminPass123!", Role.ADMIN);
		createUser("Lead Coordinator", "coord@relieflink.org", "CoordPass123!", Role.COORDINATOR);
		createUser("Partner One", "partner1@relieflink.org", "PartnerPass123!", Role.PARTNER);
		createUser("Partner Two", "partner2@relieflink.org", "PartnerPass123!", Role.PARTNER);
		createUser("Field Volunteer", "volunteer@relieflink.org", "VolunteerPass123!", Role.VOLUNTEER);

		adminToken = login("admin@relieflink.org", "AdminPass123!");
		coordToken = login("coord@relieflink.org", "CoordPass123!");
		partnerToken = login("partner1@relieflink.org", "PartnerPass123!");
		secondPartnerToken = login("partner2@relieflink.org", "PartnerPass123!");
		volunteerToken = login("volunteer@relieflink.org", "VolunteerPass123!");
	}

	@Test
	void registerOrganizationSucceedsWithDefaultPendingAndAuditEvent() throws Exception {
		String payload = objectMapper.writeValueAsString(Map.of(
			"name", "Hope Relief NGO",
			"type", "NGO",
			"contactPerson", "Asha Rao",
			"contactNumber", "+91 9876543210",
			"serviceArea", "Coastal Zone",
			"verificationStatus", "VERIFIED"
		));

		MvcResult result = mockMvc.perform(post("/api/partners")
				.header("Authorization", "Bearer " + partnerToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content(payload))
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.name").value("Hope Relief NGO"))
			.andExpect(jsonPath("$.type").value("NGO"))
			.andExpect(jsonPath("$.verificationStatus").value("PENDING"))
			.andExpect(jsonPath("$.passwordHash").doesNotExist())
			.andReturn();

		long orgId = objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();

		// Duplicate registration -> 409
		mockMvc.perform(post("/api/partners")
				.header("Authorization", "Bearer " + partnerToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content(payload))
			.andExpect(status().isConflict());

		List<AuditEvent> events = auditEventRepo.findByEntityTypeAndEntityIdOrderByCreatedAtDescIdDesc(
			"PartnerOrganization", orgId
		);
		assertThat(events).hasSize(1);
		assertThat(events.get(0).getAction()).isEqualTo("PARTNER_REGISTERED");
		assertThat(events.get(0).getActor().getEmail()).isEqualTo("partner1@relieflink.org");
	}

	@Test
	void registerOrganizationRejectsInvalidInputsAndUnauthorizedRoles() throws Exception {
		// Missing fields -> 400
		mockMvc.perform(post("/api/partners")
				.header("Authorization", "Bearer " + partnerToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"name\":\"\",\"type\":\"\",\"contactPerson\":\"\",\"contactNumber\":\"\",\"serviceArea\":\"\"}"))
			.andExpect(status().isBadRequest());

		// Invalid contact number -> 400
		mockMvc.perform(post("/api/partners")
				.header("Authorization", "Bearer " + partnerToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content(objectMapper.writeValueAsString(Map.of(
					"name", "Org",
					"type", "NGO",
					"contactPerson", "Rep",
					"contactNumber", "123",
					"serviceArea", "North"
				))))
			.andExpect(status().isBadRequest());

		// Invalid organization type -> 400
		mockMvc.perform(post("/api/partners")
				.header("Authorization", "Bearer " + partnerToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content(objectMapper.writeValueAsString(Map.of(
					"name", "Org",
					"type", "UnknownType",
					"contactPerson", "Rep",
					"contactNumber", "9876543210",
					"serviceArea", "North"
				))))
			.andExpect(status().isBadRequest());

		// Coordinator & Volunteer denied -> 403
		String validPayload = objectMapper.writeValueAsString(Map.of(
			"name", "Org",
			"type", "NGO",
			"contactPerson", "Rep",
			"contactNumber", "9876543210",
			"serviceArea", "North"
		));
		mockMvc.perform(post("/api/partners")
				.header("Authorization", "Bearer " + coordToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content(validPayload))
			.andExpect(status().isForbidden());

		mockMvc.perform(post("/api/partners")
				.header("Authorization", "Bearer " + volunteerToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content(validPayload))
			.andExpect(status().isForbidden());
	}

	@Test
	void partnerProfileLifecycleHandlesNotFoundPendingRejectedVerifiedAndIsolation() throws Exception {
		// Before registration -> 404
		mockMvc.perform(get("/api/partners/me")
				.header("Authorization", "Bearer " + partnerToken))
			.andExpect(status().isNotFound());

		long orgId = registerPartnerOrg(partnerToken, "Care Network", "NGO", "District A");

		// Retrieve own organization -> 200
		mockMvc.perform(get("/api/partners/me")
				.header("Authorization", "Bearer " + partnerToken))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.id").value(orgId))
			.andExpect(jsonPath("$.verificationStatus").value("PENDING"));

		// Second partner cannot see Partner 1's org via /me or coordinator endpoint
		mockMvc.perform(get("/api/partners/me")
				.header("Authorization", "Bearer " + secondPartnerToken))
			.andExpect(status().isNotFound());
		mockMvc.perform(get("/api/coordinator/partners/" + orgId)
				.header("Authorization", "Bearer " + secondPartnerToken))
			.andExpect(status().isForbidden());

		// Update PENDING organization -> 200, stays PENDING
		mockMvc.perform(put("/api/partners/me")
				.header("Authorization", "Bearer " + partnerToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content(objectMapper.writeValueAsString(Map.of(
					"name", "Care Network Updated",
					"type", "Community Organization",
					"contactPerson", "Ravi Kumar",
					"contactNumber", "9988776655",
					"serviceArea", "District B"
				))))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.name").value("Care Network Updated"))
			.andExpect(jsonPath("$.verificationStatus").value("PENDING"));

		// Coordinator cannot approve or access PENDING org -> 403/404; Admin approves -> VERIFIED
		mockMvc.perform(patch("/api/admin/partners/" + orgId + "/approve")
				.header("Authorization", "Bearer " + coordToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"remarks\":\"Unauthorized\"}"))
			.andExpect(status().isForbidden());
		mockMvc.perform(get("/api/coordinator/partners/" + orgId)
				.header("Authorization", "Bearer " + coordToken))
			.andExpect(status().isForbidden());

		mockMvc.perform(patch("/api/admin/partners/" + orgId + "/approve")
				.header("Authorization", "Bearer " + adminToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"remarks\":\"Verified documents\"}"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.verificationStatus").value("VERIFIED"))
			.andExpect(jsonPath("$.verifiedByEmail").value("admin@relieflink.org"))
			.andExpect(jsonPath("$.verifiedAt").isNotEmpty());

		// Coordinator can view VERIFIED partner read-only
		mockMvc.perform(get("/api/coordinator/partners/" + orgId)
				.header("Authorization", "Bearer " + coordToken))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.verificationStatus").value("VERIFIED"));

		// Verified organization cannot change identity fields (name/type/area) -> 409
		mockMvc.perform(put("/api/partners/me")
				.header("Authorization", "Bearer " + partnerToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content(objectMapper.writeValueAsString(Map.of(
					"name", "Tampered Org Name",
					"type", "Community Organization",
					"contactPerson", "Ravi Kumar",
					"contactNumber", "9988776655",
					"serviceArea", "District B"
				))))
			.andExpect(status().isConflict());

		// Verified organization can update contact details -> 200
		mockMvc.perform(put("/api/partners/me")
				.header("Authorization", "Bearer " + partnerToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content(objectMapper.writeValueAsString(Map.of(
					"name", "Care Network Updated",
					"type", "Community Organization",
					"contactPerson", "Sita Devi",
					"contactNumber", "9123456789",
					"serviceArea", "District B"
				))))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.contactPerson").value("Sita Devi"))
			.andExpect(jsonPath("$.contactNumber").value("9123456789"));
	}

	@Test
	void verificationRejectionResubmissionAndAuditHistoryWorkProperly() throws Exception {
		long orgId = registerPartnerOrg(partnerToken, "Metro Aid", "Healthcare Organization", "Ward 9");

		// PENDING cannot resubmit -> 409
		mockMvc.perform(post("/api/partners/me/resubmit")
				.header("Authorization", "Bearer " + partnerToken))
			.andExpect(status().isConflict());

		// Partner self-approval, Coordinator & Volunteer verification denied -> 403
		mockMvc.perform(patch("/api/admin/partners/" + orgId + "/approve")
				.header("Authorization", "Bearer " + partnerToken))
			.andExpect(status().isForbidden());
		mockMvc.perform(patch("/api/admin/partners/" + orgId + "/approve")
				.header("Authorization", "Bearer " + coordToken))
			.andExpect(status().isForbidden());
		mockMvc.perform(patch("/api/admin/partners/" + orgId + "/reject")
				.header("Authorization", "Bearer " + volunteerToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"reason\":\"No permission\"}"))
			.andExpect(status().isForbidden());

		// Rejection without reason fails -> 400
		mockMvc.perform(patch("/api/admin/partners/" + orgId + "/reject")
				.header("Authorization", "Bearer " + adminToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"reason\":\"   \"}"))
			.andExpect(status().isBadRequest());

		// Admin rejects with reason -> 200 REJECTED
		mockMvc.perform(patch("/api/admin/partners/" + orgId + "/reject")
				.header("Authorization", "Bearer " + adminToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"reason\":\"Incomplete service area details\"}"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.verificationStatus").value("REJECTED"))
			.andExpect(jsonPath("$.verificationRemarks").value("Incomplete service area details"));

		// Approving a REJECTED org directly fails -> 409
		mockMvc.perform(patch("/api/admin/partners/" + orgId + "/approve")
				.header("Authorization", "Bearer " + adminToken))
			.andExpect(status().isConflict());

		// Partner updates REJECTED org -> stays REJECTED until resubmission
		mockMvc.perform(put("/api/partners/me")
				.header("Authorization", "Bearer " + partnerToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content(objectMapper.writeValueAsString(Map.of(
					"name", "Metro Aid",
					"type", "Healthcare Organization",
					"contactPerson", "Dr. Nair",
					"contactNumber", "9876501234",
					"serviceArea", "Ward 9 and East Zone"
				))))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.verificationStatus").value("REJECTED"));

		// Partner resubmits -> returns to PENDING and clears rejection remarks
		mockMvc.perform(post("/api/partners/me/resubmit")
				.header("Authorization", "Bearer " + partnerToken))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.verificationStatus").value("PENDING"))
			.andExpect(jsonPath("$.verificationRemarks").doesNotExist());

		// Admin approves after resubmission -> VERIFIED; duplicate approval fails -> 409
		mockMvc.perform(patch("/api/admin/partners/" + orgId + "/approve")
				.header("Authorization", "Bearer " + adminToken))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.verificationStatus").value("VERIFIED"));

		mockMvc.perform(patch("/api/admin/partners/" + orgId + "/approve")
				.header("Authorization", "Bearer " + adminToken))
			.andExpect(status().isConflict());

		// VERIFIED cannot resubmit -> 409
		mockMvc.perform(post("/api/partners/me/resubmit")
				.header("Authorization", "Bearer " + partnerToken))
			.andExpect(status().isConflict());

		// Audit history preserves all 5 lifecycle events in chronological/reverse order
		List<AuditEvent> events = auditEventRepo.findByEntityTypeAndEntityIdOrderByCreatedAtDescIdDesc(
			"PartnerOrganization", orgId
		);
		assertThat(events).extracting(AuditEvent::getAction).containsExactly(
			"PARTNER_VERIFIED",
			"PARTNER_RESUBMITTED",
			"PARTNER_PROFILE_UPDATED",
			"PARTNER_REJECTED",
			"PARTNER_REGISTERED"
		);
	}

	@Test
	void concurrentVerificationConflictIsHandledSafelyByOptimisticLocking() throws Exception {
		long orgId = registerPartnerOrg(partnerToken, "Concurrent Org", "NGO", "Zone 1");

		PartnerOrganization staleSnapshot = partnerRepo.findById(orgId).orElseThrow();

		// Admin 1 approves via API (increments @Version in DB)
		mockMvc.perform(patch("/api/admin/partners/" + orgId + "/approve")
				.header("Authorization", "Bearer " + adminToken))
			.andExpect(status().isOk());

		// Stale entity save simulates concurrent second coordinator transaction
		staleSnapshot.setVerificationStatus(VerificationStatus.REJECTED);
		assertThatThrownBy(() -> partnerRepo.saveAndFlush(staleSnapshot))
			.isInstanceOf(ObjectOptimisticLockingFailureException.class);
	}

	@Test
	void verificationEnforcementAllowsOnlyVerifiedPartners() throws Exception {
		// Partner without organization -> denied
		assertThatThrownBy(() -> partnerVerificationService.requireVerifiedPartner("partner1@relieflink.org"))
			.isInstanceOf(AccessDeniedException.class);

		long orgId = registerPartnerOrg(partnerToken, "Verify Gate Org", "NGO", "South Zone");

		// PENDING -> denied
		assertThatThrownBy(() -> partnerVerificationService.requireVerifiedPartner("partner1@relieflink.org"))
			.isInstanceOf(AccessDeniedException.class);

		// REJECTED -> denied
		mockMvc.perform(patch("/api/admin/partners/" + orgId + "/reject")
				.header("Authorization", "Bearer " + adminToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"reason\":\"Needs correction\"}"))
			.andExpect(status().isOk());
		assertThatThrownBy(() -> partnerVerificationService.requireVerifiedPartner("partner1@relieflink.org"))
			.isInstanceOf(AccessDeniedException.class);

		// Resubmit & approve -> VERIFIED -> passes
		mockMvc.perform(post("/api/partners/me/resubmit")
				.header("Authorization", "Bearer " + partnerToken))
			.andExpect(status().isOk());
		mockMvc.perform(patch("/api/admin/partners/" + orgId + "/approve")
				.header("Authorization", "Bearer " + adminToken))
			.andExpect(status().isOk());

		PartnerOrganization verified = partnerVerificationService.requireVerifiedPartner("partner1@relieflink.org");
		assertThat(verified.getId()).isEqualTo(orgId);
		assertThat(verified.getVerificationStatus()).isEqualTo(VerificationStatus.VERIFIED);
	}

	@Test
	void adminAndCoordinatorListsSupportSearchFiltersPaginationSortingAndAuthorization() throws Exception {
		long org1 = registerPartnerOrg(partnerToken, "Alpha Relief", "NGO", "North Valley");
		registerPartnerOrg(secondPartnerToken, "Beta Medical", "Healthcare Organization", "South Coast");

		mockMvc.perform(patch("/api/admin/partners/" + org1 + "/approve")
				.header("Authorization", "Bearer " + adminToken))
			.andExpect(status().isOk());

		// Admin search by name
		mockMvc.perform(get("/api/admin/partners")
				.header("Authorization", "Bearer " + adminToken)
				.param("search", "alpha"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.totalElements").value(1))
			.andExpect(jsonPath("$.content[0].name").value("Alpha Relief"));

		// Admin filter by status, type, and area
		mockMvc.perform(get("/api/admin/partners")
				.header("Authorization", "Bearer " + adminToken)
				.param("status", "PENDING")
				.param("type", "Healthcare Organization")
				.param("area", "South"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.totalElements").value(1))
			.andExpect(jsonPath("$.content[0].name").value("Beta Medical"));

		// Admin pagination and sorting
		mockMvc.perform(get("/api/admin/partners")
				.header("Authorization", "Bearer " + adminToken)
				.param("page", "0")
				.param("size", "1")
				.param("sort", "name,asc"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.totalElements").value(2))
			.andExpect(jsonPath("$.totalPages").value(2))
			.andExpect(jsonPath("$.content[0].name").value("Alpha Relief"));

		// Invalid sort field -> 400
		mockMvc.perform(get("/api/admin/partners")
				.header("Authorization", "Bearer " + adminToken)
				.param("sort", "passwordHash,asc"))
			.andExpect(status().isBadRequest());

		// Coordinator /api/coordinator/partners sees ONLY VERIFIED organizations (Beta Medical PENDING excluded)
		mockMvc.perform(get("/api/coordinator/partners")
				.header("Authorization", "Bearer " + coordToken))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.totalElements").value(1))
			.andExpect(jsonPath("$.content[0].name").value("Alpha Relief"));

		// Unauthorized roles -> 403 / 401
		mockMvc.perform(get("/api/admin/partners")
				.header("Authorization", "Bearer " + coordToken))
			.andExpect(status().isForbidden());
		mockMvc.perform(get("/api/coordinator/partners")
				.header("Authorization", "Bearer " + partnerToken))
			.andExpect(status().isForbidden());
		mockMvc.perform(get("/api/coordinator/partners")
				.header("Authorization", "Bearer " + volunteerToken))
			.andExpect(status().isForbidden());
		mockMvc.perform(get("/api/coordinator/partners"))
			.andExpect(status().isUnauthorized());
	}

	@Test
	void partnerMultipartRegistrationWithNgoCertificateBlocksOffersUntilAdminApproves() throws Exception {
		byte[] validPdfBytes = "%PDF-1.4\n1 0 obj\n<<>>\nendobj\ntrailer\n<<>>\n%%EOF"
			.getBytes(java.nio.charset.StandardCharsets.UTF_8);
		String dataJson = objectMapper.writeValueAsString(Map.of(
			"name", "Cert Aid NGO",
			"type", "NGO",
			"contactPerson", "Kiran Verma",
			"contactNumber", "9876543210",
			"serviceArea", "Harbor District",
			"certificateNumber", "NGO-IND-2026-884"
		));
		MockMultipartFile dataPart = new MockMultipartFile(
			"data", "", MediaType.APPLICATION_JSON_VALUE,
			dataJson.getBytes(java.nio.charset.StandardCharsets.UTF_8)
		);
		MockMultipartFile invalidFile = new MockMultipartFile(
			"certificate", "notes.txt", MediaType.TEXT_PLAIN_VALUE,
			"plain text".getBytes(java.nio.charset.StandardCharsets.UTF_8)
		);

		mockMvc.perform(MockMvcRequestBuilders.multipart("/api/partners")
				.file(dataPart)
				.file(invalidFile)
				.header("Authorization", "Bearer " + partnerToken))
			.andExpect(status().isUnsupportedMediaType());

		MockMultipartFile pdfFile = new MockMultipartFile(
			"certificate", "ngo-cert.pdf", MediaType.APPLICATION_PDF_VALUE, validPdfBytes
		);
		MvcResult regResult = mockMvc.perform(MockMvcRequestBuilders.multipart("/api/partners")
				.file(dataPart)
				.file(pdfFile)
				.header("Authorization", "Bearer " + partnerToken))
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.name").value("Cert Aid NGO"))
			.andExpect(jsonPath("$.certificateNumber").value("NGO-REG".equals("NGO-IND-2026-884") ? "" : "NGO-IND-2026-884"))
			.andExpect(jsonPath("$.certificateFileName").value("ngo-cert.pdf"))
			.andExpect(jsonPath("$.hasCertificate").value(true))
			.andExpect(jsonPath("$.certificateStoragePath").doesNotExist())
			.andExpect(jsonPath("$.verificationStatus").value("PENDING"))
			.andReturn();

		long orgId = objectMapper.readTree(regResult.getResponse().getContentAsString()).get("id").asLong();

		// Partner can sign in and download own certificate, but cannot publish offers while PENDING
		mockMvc.perform(get("/api/partners/me/certificate")
				.header("Authorization", "Bearer " + partnerToken))
			.andExpect(status().isOk());

		String offerPayload = objectMapper.writeValueAsString(Map.of(
			"resourceName", "Dry Rations",
			"category", "FOOD",
			"quantity", 50,
			"unit", "KG",
			"area", "Harbor District",
			"availableFrom", java.time.LocalDateTime.now().minusHours(1).withNano(0).toString(),
			"availableUntil", java.time.LocalDateTime.now().plusDays(5).withNano(0).toString()
		));
		mockMvc.perform(post("/api/partner/offers")
				.header("Authorization", "Bearer " + partnerToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content(offerPayload))
			.andExpect(status().isForbidden());

		// Admin downloads certificate and approves -> offer creation succeeds
		MvcResult adminDownload = mockMvc.perform(get("/api/admin/partners/" + orgId + "/certificate")
				.header("Authorization", "Bearer " + adminToken))
			.andExpect(status().isOk())
			.andReturn();
		assertThat(adminDownload.getResponse().getContentAsByteArray()).isEqualTo(validPdfBytes);

		mockMvc.perform(patch("/api/admin/partners/" + orgId + "/approve")
				.header("Authorization", "Bearer " + adminToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"remarks\":\"NGO certificate verified\"}"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.verificationStatus").value("VERIFIED"));

		mockMvc.perform(post("/api/partner/offers")
				.header("Authorization", "Bearer " + partnerToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content(offerPayload))
			.andExpect(status().isCreated());
	}

	private long registerPartnerOrg(String token, String name, String type, String area) throws Exception {
		String payload = objectMapper.writeValueAsString(Map.of(
			"name", name,
			"type", type,
			"contactPerson", "Contact Rep",
			"contactNumber", "9876543210",
			"serviceArea", area
		));
		MvcResult result = mockMvc.perform(post("/api/partners")
				.header("Authorization", "Bearer " + token)
				.contentType(MediaType.APPLICATION_JSON)
				.content(payload))
			.andExpect(status().isCreated())
			.andReturn();
		return objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
	}

	private User createUser(String name, String email, String rawPassword, Role role) {
		User user = new User();
		user.setName(name);
		user.setEmail(email);
		user.setPasswordHash(passwordEncoder.encode(rawPassword));
		user.setRole(role);
		return userRepo.save(user);
	}

	private String login(String email, String password) throws Exception {
		String payload = objectMapper.writeValueAsString(Map.of("email", email, "password", password));
		MvcResult result = mockMvc.perform(post("/api/auth/login")
				.contentType(MediaType.APPLICATION_JSON)
				.content(payload))
			.andExpect(status().isOk())
			.andReturn();
		JsonNode node = objectMapper.readTree(result.getResponse().getContentAsString());
		return node.get("token").asText();
	}
}
