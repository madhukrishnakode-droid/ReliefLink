package com.relieflink;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.relieflink.exceptions.ConflictException;
import com.relieflink.models.AidNeed;
import com.relieflink.models.Allocation;
import com.relieflink.models.AllocationStatus;
import com.relieflink.models.AuditEvent;
import com.relieflink.models.NeedStatus;
import com.relieflink.models.OfferStatus;
import com.relieflink.models.PartnerOrganization;
import com.relieflink.models.ResourceOffer;
import com.relieflink.models.Role;
import com.relieflink.models.UrgencyLevel;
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
import com.relieflink.services.NeedExpiryService;
import com.relieflink.services.NeedVerificationService;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AidNeedIntegrationTest {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private UserRepo userRepo;

	@Autowired
	private PartnerRepo partnerRepo;

	@Autowired
	private AidNeedRepo aidNeedRepo;

	@Autowired
	private ResourceOfferRepo resourceOfferRepo;

	@Autowired
	private DeliveryProofRepo deliveryProofRepo;

	@Autowired
	private DispatchTaskRepo dispatchTaskRepo;

	@Autowired
	private AllocationRepo allocationRepo;

	@Autowired
	private AuditEventRepo auditEventRepo;

	@Autowired
	private NotificationRepo notificationRepo;

	@Autowired
	private PasswordEncoder passwordEncoder;

	@Autowired
	private NeedExpiryService needExpiryService;

	@Autowired
	private NeedVerificationService needVerificationService;

	private final ObjectMapper objectMapper = new ObjectMapper();
	private static final DateTimeFormatter ISO_FORMAT = DateTimeFormatter.ISO_LOCAL_DATE_TIME;

	private User coordinator;
	private User partnerUser;
	private String coordToken;
	private String partnerToken;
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

		coordinator = createUser("Need Coordinator", "coord.needs@relieflink.org", "CoordPass123!", Role.COORDINATOR);
		partnerUser = createUser("Need Partner", "partner.needs@relieflink.org", "PartnerPass123!", Role.PARTNER);
		createUser("Need Volunteer", "vol.needs@relieflink.org", "VolunteerPass123!", Role.VOLUNTEER);

		coordToken = login("coord.needs@relieflink.org", "CoordPass123!");
		partnerToken = login("partner.needs@relieflink.org", "PartnerPass123!");
		volunteerToken = login("vol.needs@relieflink.org", "VolunteerPass123!");
	}

	@Test
	void createNeedValidatesInputsEnforcesRolesAndDefaultsToPending() throws Exception {
		String futureDeadline = LocalDateTime.now().plusDays(3).withNano(0).format(ISO_FORMAT);

		// Valid fractional KG need -> 201 PENDING
		String payload = objectMapper.writeValueAsString(Map.of(
			"category", "FOOD",
			"quantity", 12.5,
			"unit", "KG",
			"urgency", "HIGH",
			"area", "East Coastal Ward",
			"householdSizeBand", "3–5",
			"description", "Dry rice and pulses",
			"validUntil", futureDeadline,
			"status", "OPEN"
		));

		MvcResult result = mockMvc.perform(post("/api/coordinator/needs")
				.header("Authorization", "Bearer " + coordToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content(payload))
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.status").value("PENDING"))
			.andExpect(jsonPath("$.category").value("FOOD"))
			.andExpect(jsonPath("$.unit").value("KG"))
			.andExpect(jsonPath("$.householdSizeBand").value("3-5"))
			.andExpect(jsonPath("$.creatorEmail").value("coord.needs@relieflink.org"))
			.andReturn();

		long needId = objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();

		List<AuditEvent> events = auditEventRepo.findByEntityTypeAndEntityIdOrderByCreatedAtDescIdDesc("AidNeed", needId);
		assertThat(events).hasSize(1);
		assertThat(events.get(0).getAction()).isEqualTo("NEED_CREATED");
		assertThat(events.get(0).getActor().getEmail()).isEqualTo("coord.needs@relieflink.org");

		// Fractional quantity disallowed for non-fractional unit KIT -> 400
		mockMvc.perform(post("/api/coordinator/needs")
				.header("Authorization", "Bearer " + coordToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content(objectMapper.writeValueAsString(Map.of(
					"category", "HYGIENE",
					"quantity", 2.5,
					"unit", "KIT",
					"urgency", "MEDIUM",
					"area", "North Zone",
					"validUntil", futureDeadline
				))))
			.andExpect(status().isBadRequest());

		// Invalid category, zero/negative quantity, invalid unit, invalid urgency, missing fields, past deadline -> 400
		for (String badBody : List.of(
			buildNeedJson("INVALID_CAT", 5, "KG", "LOW", "Area", futureDeadline),
			buildNeedJson("FOOD", 0, "KG", "LOW", "Area", futureDeadline),
			buildNeedJson("FOOD", -3, "KG", "LOW", "Area", futureDeadline),
			buildNeedJson("FOOD", 5, "TON", "LOW", "Area", futureDeadline),
			"{\"category\":\"FOOD\",\"quantity\":5,\"unit\":\"KG\",\"urgency\":\"SUPER_URGENT\",\"area\":\"Area\",\"validUntil\":\"" + futureDeadline + "\"}",
			"{\"category\":\"\",\"quantity\":null,\"unit\":\"\",\"urgency\":null,\"area\":\"\",\"validUntil\":null}",
			buildNeedJson("FOOD", 5, "KG", "LOW", "Area", LocalDateTime.now().minusHours(2).withNano(0).format(ISO_FORMAT))
		)) {
			mockMvc.perform(post("/api/coordinator/needs")
					.header("Authorization", "Bearer " + coordToken)
					.contentType(MediaType.APPLICATION_JSON)
					.content(badBody))
				.andExpect(status().isBadRequest());
		}

		// Partner and Volunteer cannot create needs -> 403
		mockMvc.perform(post("/api/coordinator/needs")
				.header("Authorization", "Bearer " + partnerToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content(payload))
			.andExpect(status().isForbidden());
		mockMvc.perform(post("/api/coordinator/needs")
				.header("Authorization", "Bearer " + volunteerToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content(payload))
			.andExpect(status().isForbidden());
	}

	@Test
	void updateNeedEnforcesStatusRulesAndLocksMaterialFieldsAfterVerification() throws Exception {
		String future1 = LocalDateTime.now().plusDays(4).withNano(0).format(ISO_FORMAT);
		String future2 = LocalDateTime.now().plusDays(6).withNano(0).format(ISO_FORMAT);

		long needId = createNeedViaApi("WATER", 20, "LITRE", "MEDIUM", "Harbor Ward", future1);

		// Update PENDING need -> all fields updated, remains PENDING
		mockMvc.perform(put("/api/coordinator/needs/" + needId)
				.header("Authorization", "Bearer " + coordToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content(objectMapper.writeValueAsString(Map.of(
					"category", "FOOD",
					"quantity", 25,
					"unit", "PACKET",
					"urgency", "HIGH",
					"area", "Harbor East",
					"householdSizeBand", "6-10",
					"description", "Updated food packets",
					"validUntil", future2,
					"status", "FULFILLED"
				))))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.category").value("FOOD"))
			.andExpect(jsonPath("$.quantity").value(25))
			.andExpect(jsonPath("$.status").value("PENDING"));

		// Verify PENDING -> OPEN
		mockMvc.perform(patch("/api/coordinator/needs/" + needId + "/verify")
				.header("Authorization", "Bearer " + coordToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"remarks\":\"Confirmed by field team\"}"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.status").value("OPEN"));

		// Material change on OPEN need rejected -> 409
		mockMvc.perform(put("/api/coordinator/needs/" + needId)
				.header("Authorization", "Bearer " + coordToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content(objectMapper.writeValueAsString(Map.of(
					"category", "FOOD",
					"quantity", 99,
					"unit", "PACKET",
					"urgency", "HIGH",
					"area", "Harbor East",
					"validUntil", future2
				))))
			.andExpect(status().isConflict());

		// Non-material & urgency update on OPEN need succeeds -> 200
		mockMvc.perform(put("/api/coordinator/needs/" + needId)
				.header("Authorization", "Bearer " + coordToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content(objectMapper.writeValueAsString(Map.of(
					"category", "FOOD",
					"quantity", 25,
					"unit", "PACKET",
					"urgency", "CRITICAL",
					"area", "Harbor East",
					"householdSizeBand", "11+",
					"description", "Prioritized for shelter families",
					"validUntil", future2
				))))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.urgency").value("CRITICAL"))
			.andExpect(jsonPath("$.description").value("Prioritized for shelter families"));

		// FULFILLED and EXPIRED needs reject editing -> 409
		AidNeed entity = aidNeedRepo.findById(needId).orElseThrow();
		entity.setStatus(NeedStatus.FULFILLED);
		entity = aidNeedRepo.saveAndFlush(entity);

		mockMvc.perform(put("/api/coordinator/needs/" + needId)
				.header("Authorization", "Bearer " + coordToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content(buildNeedJson("FOOD", 25, "PACKET", "CRITICAL", "Harbor East", future2)))
			.andExpect(status().isConflict());

		entity.setStatus(NeedStatus.EXPIRED);
		aidNeedRepo.saveAndFlush(entity);

		mockMvc.perform(put("/api/coordinator/needs/" + needId)
				.header("Authorization", "Bearer " + coordToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content(buildNeedJson("FOOD", 25, "PACKET", "CRITICAL", "Harbor East", future2)))
			.andExpect(status().isConflict());
	}

	@Test
	void verificationRejectionCancellationAndConcurrentConflictsWorkProperly() throws Exception {
		String future = LocalDateTime.now().plusDays(5).withNano(0).format(ISO_FORMAT);
		long need1 = createNeedViaApi("SHELTER", 10, "KIT", "HIGH", "River Ward", future);

		// Unauthorized verification -> 403
		mockMvc.perform(patch("/api/coordinator/needs/" + need1 + "/verify")
				.header("Authorization", "Bearer " + partnerToken))
			.andExpect(status().isForbidden());

		// Concurrent verification check via stale snapshot
		AidNeed stale = aidNeedRepo.findById(need1).orElseThrow();

		// Verify PENDING -> OPEN
		mockMvc.perform(patch("/api/coordinator/needs/" + need1 + "/verify")
				.header("Authorization", "Bearer " + coordToken))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.status").value("OPEN"))
			.andExpect(jsonPath("$.verifiedByEmail").value("coord.needs@relieflink.org"))
			.andExpect(jsonPath("$.verifiedAt").isNotEmpty());

		// Duplicate verification -> 409
		mockMvc.perform(patch("/api/coordinator/needs/" + need1 + "/verify")
				.header("Authorization", "Bearer " + coordToken))
			.andExpect(status().isConflict());

		// Stale entity save fails with optimistic locking exception
		stale.setStatus(NeedStatus.REJECTED);
		assertThatThrownBy(() -> aidNeedRepo.saveAndFlush(stale))
			.isInstanceOf(ObjectOptimisticLockingFailureException.class);

		// Reject without reason fails -> 400
		long need2 = createNeedViaApi("CLOTHING", 15, "BOX", "LOW", "West Ward", future);
		mockMvc.perform(patch("/api/coordinator/needs/" + need2 + "/reject")
				.header("Authorization", "Bearer " + coordToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"reason\":\"  \"}"))
			.andExpect(status().isBadRequest());

		// Valid rejection -> 200 REJECTED, then invalid verify -> 409
		mockMvc.perform(patch("/api/coordinator/needs/" + need2 + "/reject")
				.header("Authorization", "Bearer " + coordToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"reason\":\"Duplicate entry for West Ward\"}"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.status").value("REJECTED"))
			.andExpect(jsonPath("$.verificationRemarks").value("Duplicate entry for West Ward"));

		mockMvc.perform(patch("/api/coordinator/needs/" + need2 + "/verify")
				.header("Authorization", "Bearer " + coordToken))
			.andExpect(status().isConflict());

		// Cancel eligible PENDING and OPEN needs
		long pendingCancel = createNeedViaApi("HYGIENE", 8, "KIT", "MEDIUM", "Camp A", future);
		mockMvc.perform(patch("/api/coordinator/needs/" + pendingCancel + "/cancel")
				.header("Authorization", "Bearer " + coordToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"reason\":\"Supplied locally\"}"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.status").value("CANCELLED"))
			.andExpect(jsonPath("$.verificationRemarks").value("Supplied locally"));

		long openCancel = createNeedViaApi("OTHER", 4, "UNIT", "LOW", "Camp B", future);
		mockMvc.perform(patch("/api/coordinator/needs/" + openCancel + "/verify")
				.header("Authorization", "Bearer " + coordToken))
			.andExpect(status().isOk());
		mockMvc.perform(patch("/api/coordinator/needs/" + openCancel + "/cancel")
				.header("Authorization", "Bearer " + coordToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"reason\":\"No longer needed\"}"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.status").value("CANCELLED"));

		// Cancellation blocked when active allocation exists -> 409
		PartnerOrganization org = new PartnerOrganization();
		org.setUser(partnerUser);
		org.setName("Alloc Partner");
		org.setType("NGO");
		org.setContactPerson("Rep");
		org.setContactNumber("9876543210");
		org.setServiceArea("River Ward");
		org.setVerificationStatus(VerificationStatus.VERIFIED);
		org = partnerRepo.save(org);

		ResourceOffer offer = new ResourceOffer();
		offer.setPartner(org);
		offer.setResourceName("Shelter Kits");
		offer.setCategory("SHELTER");
		offer.setQuantity(new BigDecimal("10.00"));
		offer.setUnit("KIT");
		offer.setArea("River Ward");
		offer.setStatus(OfferStatus.AVAILABLE);
		offer = resourceOfferRepo.save(offer);

		AidNeed needWithAlloc = aidNeedRepo.findById(need1).orElseThrow();
		Allocation alloc = new Allocation();
		alloc.setNeed(needWithAlloc);
		alloc.setOffer(offer);
		alloc.setAllocatedQty(new BigDecimal("4.00"));
		alloc.setCreatedBy(coordinator);
		alloc.setStatus(AllocationStatus.CONFIRMED);
		allocationRepo.save(alloc);

		mockMvc.perform(patch("/api/coordinator/needs/" + need1 + "/cancel")
				.header("Authorization", "Bearer " + coordToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"reason\":\"Attempt cancel with allocation\"}"))
			.andExpect(status().isConflict());

		// Fulfilled need cannot be cancelled -> 409
		needWithAlloc.setStatus(NeedStatus.FULFILLED);
		aidNeedRepo.saveAndFlush(needWithAlloc);
		mockMvc.perform(patch("/api/coordinator/needs/" + need1 + "/cancel")
				.header("Authorization", "Bearer " + coordToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"reason\":\"Attempt cancel fulfilled\"}"))
			.andExpect(status().isConflict());
	}

	@Test
	void expiryTransitionsEligibleStatusesIdempotentlyAndBlocksExpiredVerificationOrMatching() throws Exception {
		AidNeed pendingExpired = createNeedEntity(NeedStatus.PENDING, LocalDateTime.now().minusMinutes(30));
		AidNeed openExpired = createNeedEntity(NeedStatus.OPEN, LocalDateTime.now().minusMinutes(20));
		AidNeed partialExpired = createNeedEntity(NeedStatus.PARTIALLY_FULFILLED, LocalDateTime.now().minusMinutes(10));
		AidNeed fulfilledPast = createNeedEntity(NeedStatus.FULFILLED, LocalDateTime.now().minusMinutes(10));
		AidNeed openValid = createNeedEntity(NeedStatus.OPEN, LocalDateTime.now().plusDays(2));

		// Even before scheduled job executes, expired OPEN need is NOT eligible for matching
		assertThat(needVerificationService.isEligibleForMatching(openExpired.getId())).isFalse();
		assertThatThrownBy(() -> needVerificationService.requireEligibleNeed(openExpired.getId()))
			.isInstanceOf(ConflictException.class);
		assertThat(needVerificationService.isEligibleForMatching(openValid.getId())).isTrue();

		// Expired PENDING need cannot be verified -> 409
		mockMvc.perform(patch("/api/coordinator/needs/" + pendingExpired.getId() + "/verify")
				.header("Authorization", "Bearer " + coordToken))
			.andExpect(status().isConflict());

		// Scheduled expiry job transitions PENDING, OPEN, PARTIALLY_FULFILLED -> EXPIRED, leaves FULFILLED
		int count1 = needExpiryService.expireOverdueNeeds();
		assertThat(count1).isEqualTo(3);

		assertThat(aidNeedRepo.findById(pendingExpired.getId()).orElseThrow().getStatus()).isEqualTo(NeedStatus.EXPIRED);
		assertThat(aidNeedRepo.findById(openExpired.getId()).orElseThrow().getStatus()).isEqualTo(NeedStatus.EXPIRED);
		assertThat(aidNeedRepo.findById(partialExpired.getId()).orElseThrow().getStatus()).isEqualTo(NeedStatus.EXPIRED);
		assertThat(aidNeedRepo.findById(fulfilledPast.getId()).orElseThrow().getStatus()).isEqualTo(NeedStatus.FULFILLED);
		assertThat(aidNeedRepo.findById(openValid.getId()).orElseThrow().getStatus()).isEqualTo(NeedStatus.OPEN);

		// Idempotent second run produces 0 transitions and no duplicate NEED_EXPIRED audit events
		int count2 = needExpiryService.expireOverdueNeeds();
		assertThat(count2).isZero();

		List<AuditEvent> expiredEvents = auditEventRepo.findByEntityTypeAndEntityIdOrderByCreatedAtDescIdDesc(
			"AidNeed", openExpired.getId()
		);
		assertThat(expiredEvents).hasSize(1);
		assertThat(expiredEvents.get(0).getAction()).isEqualTo("NEED_EXPIRED");
		assertThat(expiredEvents.get(0).getActor()).isNull();
		assertThat(expiredEvents.get(0).getDescription()).contains("SYSTEM_AUTO_EXPIRY");
	}

	@Test
	void searchFiltersUrgencyPrioritySortAndPaginationWorkCorrectly() throws Exception {
		String future = LocalDateTime.now().plusDays(5).withNano(0).format(ISO_FORMAT);

		long lowId = createNeedViaApi("FOOD", 10, "KG", "LOW", "North Sector", future);
		long critId = createNeedViaApi("WATER", 20, "LITRE", "CRITICAL", "South Sector", future);
		long medId = createNeedViaApi("FOOD", 15, "KG", "MEDIUM", "North Valley", future);
		long highId = createNeedViaApi("MEDICAL_SUPPLIES", 5, "BOX", "HIGH", "Central Hub", future);

		mockMvc.perform(patch("/api/coordinator/needs/" + critId + "/verify")
				.header("Authorization", "Bearer " + coordToken))
			.andExpect(status().isOk());

		// Urgency priority sort (CRITICAL -> HIGH -> MEDIUM -> LOW, NOT alphabetical!)
		mockMvc.perform(get("/api/coordinator/needs")
				.header("Authorization", "Bearer " + coordToken)
				.param("sort", "urgency,desc")
				.param("size", "10"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.content[0].id").value(critId))
			.andExpect(jsonPath("$.content[1].id").value(highId))
			.andExpect(jsonPath("$.content[2].id").value(medId))
			.andExpect(jsonPath("$.content[3].id").value(lowId));

		// Filter by category, urgency, status, area, and creation date range
		String todayFrom = LocalDateTime.now().minusDays(1).withNano(0).format(ISO_FORMAT);
		String todayTo = LocalDateTime.now().plusDays(1).withNano(0).format(ISO_FORMAT);
		mockMvc.perform(get("/api/coordinator/needs")
				.header("Authorization", "Bearer " + coordToken)
				.param("category", "FOOD")
				.param("area", "north")
				.param("status", "PENDING")
				.param("from", todayFrom)
				.param("to", todayTo))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.totalElements").value(2));

		// Search by need ID and pagination
		mockMvc.perform(get("/api/coordinator/needs")
				.header("Authorization", "Bearer " + coordToken)
				.param("search", String.valueOf(highId)))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.totalElements").value(1))
			.andExpect(jsonPath("$.content[0].urgency").value("HIGH"));

		mockMvc.perform(get("/api/coordinator/needs")
				.header("Authorization", "Bearer " + coordToken)
				.param("page", "0")
				.param("size", "2"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.totalElements").value(4))
			.andExpect(jsonPath("$.totalPages").value(2))
			.andExpect(jsonPath("$.content.length()").value(2));
	}

	private long createNeedViaApi(
			String category,
			double qty,
			String unit,
			String urgency,
			String area,
			String validUntil) throws Exception {
		String body = buildNeedJson(category, qty, unit, urgency, area, validUntil);
		MvcResult res = mockMvc.perform(post("/api/coordinator/needs")
				.header("Authorization", "Bearer " + coordToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content(body))
			.andExpect(status().isCreated())
			.andReturn();
		return objectMapper.readTree(res.getResponse().getContentAsString()).get("id").asLong();
	}

	private String buildNeedJson(
			String category,
			double qty,
			String unit,
			String urgency,
			String area,
			String validUntil) throws Exception {
		return objectMapper.writeValueAsString(Map.of(
			"category", category,
			"quantity", qty,
			"unit", unit,
			"urgency", urgency,
			"area", area,
			"householdSizeBand", "3-5",
			"description", "Humanitarian supply request",
			"validUntil", validUntil
		));
	}

	private AidNeed createNeedEntity(NeedStatus status, LocalDateTime validUntil) {
		AidNeed need = new AidNeed();
		need.setCreatedBy(coordinator);
		need.setCategory("FOOD");
		need.setQuantity(new BigDecimal("10.00"));
		need.setUnit("KG");
		need.setUrgency(UrgencyLevel.MEDIUM);
		need.setArea("Test Sector");
		need.setHouseholdSizeBand("3-5");
		need.setValidUntil(validUntil);
		need.setStatus(status);
		return aidNeedRepo.saveAndFlush(need);
	}

	private User createUser(String name, String email, String rawPassword, Role role) {
		User user = new User();
		user.setName(name);
		user.setEmail(email);
		user.setPasswordHash(passwordEncoder.encode(rawPassword));
		user.setRole(role);
		if (role == Role.COORDINATOR) {
			user.setAssignedAreaList(List.of(
				"East Coastal Ward", "North Zone", "Harbor East", "Harbor Ward", "River Ward",
				"West Ward", "Camp A", "Camp B", "North Sector", "South Sector", "North Valley", "Central Hub", "Test Sector"
			));
		}
		return userRepo.save(user);
	}

	private String login(String email, String password) throws Exception {
		String payload = objectMapper.writeValueAsString(Map.of("email", email, "password", password));
		MvcResult res = mockMvc.perform(post("/api/auth/login")
				.contentType(MediaType.APPLICATION_JSON)
				.content(payload))
			.andExpect(status().isOk())
			.andReturn();
		JsonNode node = objectMapper.readTree(res.getResponse().getContentAsString());
		return node.get("token").asText();
	}
}
