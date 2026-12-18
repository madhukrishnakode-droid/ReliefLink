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
import com.relieflink.services.ResourceOfferExpiryService;
import com.relieflink.services.ResourceOfferService;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ResourceOfferIntegrationTest {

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
	private ResourceOfferService resourceOfferService;

	@Autowired
	private ResourceOfferExpiryService resourceOfferExpiryService;

	private final ObjectMapper objectMapper = new ObjectMapper();
	private static final DateTimeFormatter ISO_FORMAT = DateTimeFormatter.ISO_LOCAL_DATE_TIME;

	private User coordinator;
	private User verifiedPartnerUser;
	private User pendingPartnerUser;
	private User rejectedPartnerUser;
	private PartnerOrganization verifiedOrg;
	private String coordToken;
	private String verifiedPartnerToken;
	private String pendingPartnerToken;
	private String rejectedPartnerToken;
	private String noOrgPartnerToken;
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

		coordinator = createUser("Coord", "coord.offer@relieflink.org", "CoordPass123!", Role.COORDINATOR);
		verifiedPartnerUser = createUser("Verified Rep", "verified.offer@relieflink.org", "PartnerPass123!", Role.PARTNER);
		pendingPartnerUser = createUser("Pending Rep", "pending.offer@relieflink.org", "PartnerPass123!", Role.PARTNER);
		rejectedPartnerUser = createUser("Rejected Rep", "rejected.offer@relieflink.org", "PartnerPass123!", Role.PARTNER);
		createUser("NoOrg Rep", "noorg.offer@relieflink.org", "PartnerPass123!", Role.PARTNER);
		createUser("Volunteer Rep", "vol.offer@relieflink.org", "VolunteerPass123!", Role.VOLUNTEER);

		verifiedOrg = createOrg(verifiedPartnerUser, "Verified Relief Org", VerificationStatus.VERIFIED);
		createOrg(pendingPartnerUser, "Pending Relief Org", VerificationStatus.PENDING);
		createOrg(rejectedPartnerUser, "Rejected Relief Org", VerificationStatus.REJECTED);

		coordToken = login("coord.offer@relieflink.org", "CoordPass123!");
		verifiedPartnerToken = login("verified.offer@relieflink.org", "PartnerPass123!");
		pendingPartnerToken = login("pending.offer@relieflink.org", "PartnerPass123!");
		rejectedPartnerToken = login("rejected.offer@relieflink.org", "PartnerPass123!");
		noOrgPartnerToken = login("noorg.offer@relieflink.org", "PartnerPass123!");
		volunteerToken = login("vol.offer@relieflink.org", "VolunteerPass123!");
	}

	@Test
	void publicationEnforcesVerificationInputsAndRoleAuthorization() throws Exception {
		String start = LocalDateTime.now().minusHours(1).withNano(0).format(ISO_FORMAT);
		String end = LocalDateTime.now().plusDays(5).withNano(0).format(ISO_FORMAT);

		String validBody = buildOfferJson("Rice Sacks", "FOOD", 45.5, "KG", "Harbor Warehouse", start, end);

		MvcResult res = mockMvc.perform(post("/api/partner/offers")
				.header("Authorization", "Bearer " + verifiedPartnerToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content(validBody))
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.resourceName").value("Rice Sacks"))
			.andExpect(jsonPath("$.status").value("AVAILABLE"))
			.andExpect(jsonPath("$.partnerId").value(verifiedOrg.getId()))
			.andReturn();

		long offerId = objectMapper.readTree(res.getResponse().getContentAsString()).get("id").asLong();
		List<AuditEvent> events = auditEventRepo.findByEntityTypeAndEntityIdOrderByCreatedAtDescIdDesc("ResourceOffer", offerId);
		assertThat(events).hasSize(1);
		assertThat(events.get(0).getAction()).isEqualTo("OFFER_CREATED");

		// Unverified, missing org, Coordinator, and Volunteer rejected -> 403
		for (String deniedToken : List.of(noOrgPartnerToken, pendingPartnerToken, rejectedPartnerToken, coordToken, volunteerToken)) {
			mockMvc.perform(post("/api/partner/offers")
					.header("Authorization", "Bearer " + deniedToken)
					.contentType(MediaType.APPLICATION_JSON)
					.content(validBody))
				.andExpect(status().isForbidden());
		}

		// Invalid inputs -> 400
		String pastEnd = LocalDateTime.now().minusHours(2).withNano(0).format(ISO_FORMAT);
		String laterStart = LocalDateTime.now().plusDays(6).withNano(0).format(ISO_FORMAT);
		for (String badBody : List.of(
			buildOfferJson("Zero", "FOOD", 0, "KG", "Area", start, end),
			buildOfferJson("Neg", "FOOD", -5, "KG", "Area", start, end),
			buildOfferJson("FracKit", "HYGIENE", 1.5, "KIT", "Area", start, end),
			buildOfferJson("BadCat", "INVALID", 5, "KG", "Area", start, end),
			buildOfferJson("BadUnit", "FOOD", 5, "TON", "Area", start, end),
			buildOfferJson("BadWindow", "FOOD", 5, "KG", "Area", laterStart, end),
			buildOfferJson("ExpiredWindow", "FOOD", 5, "KG", "Area", start, pastEnd)
		)) {
			mockMvc.perform(post("/api/partner/offers")
					.header("Authorization", "Bearer " + verifiedPartnerToken)
					.contentType(MediaType.APPLICATION_JSON)
					.content(badBody))
				.andExpect(status().isBadRequest());
		}
	}

	@Test
	void ownershipPreventsCrossOrganizationAccessAndPartnerWithoutOrgGetsNotFoundOnList() throws Exception {
		String start = LocalDateTime.now().minusHours(1).withNano(0).format(ISO_FORMAT);
		String end = LocalDateTime.now().plusDays(4).withNano(0).format(ISO_FORMAT);

		long offerId = publishOfferViaApi(verifiedPartnerToken, "Water Bottles", "WATER", 100, "LITRE", "East Hub", start, end);

		// Partner without org gets 404 directing to org registration
		mockMvc.perform(get("/api/partner/offers")
				.header("Authorization", "Bearer " + noOrgPartnerToken))
			.andExpect(status().isNotFound());

		// Owning partner can view list and details
		mockMvc.perform(get("/api/partner/offers")
				.header("Authorization", "Bearer " + verifiedPartnerToken))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.totalElements").value(1));

		mockMvc.perform(get("/api/partner/offers/" + offerId)
				.header("Authorization", "Bearer " + verifiedPartnerToken))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.resourceName").value("Water Bottles"));

		// Another partner cannot view, edit, or withdraw -> 404 / 403
		mockMvc.perform(get("/api/partner/offers/" + offerId)
				.header("Authorization", "Bearer " + pendingPartnerToken))
			.andExpect(status().isNotFound());

		User secondVerifiedUser = createUser("Second Verified", "verified2@relieflink.org", "PartnerPass123!", Role.PARTNER);
		createOrg(secondVerifiedUser, "Second Org", VerificationStatus.VERIFIED);
		String secondVerifiedToken = login("verified2@relieflink.org", "PartnerPass123!");

		mockMvc.perform(put("/api/partner/offers/" + offerId)
				.header("Authorization", "Bearer " + secondVerifiedToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content(buildOfferJson("Hijacked", "WATER", 10, "LITRE", "East Hub", start, end)))
			.andExpect(status().isNotFound());

		mockMvc.perform(patch("/api/partner/offers/" + offerId + "/withdraw")
				.header("Authorization", "Bearer " + secondVerifiedToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"reason\":\"Not mine\"}"))
			.andExpect(status().isNotFound());
	}

	@Test
	void updateAndQuantityAccountingRespectCommitmentsAndRecordAuditEvents() throws Exception {
		String start = LocalDateTime.now().minusHours(2).withNano(0).format(ISO_FORMAT);
		String end = LocalDateTime.now().plusDays(5).withNano(0).format(ISO_FORMAT);

		long offerId = publishOfferViaApi(verifiedPartnerToken, "Blanket Packs", "SHELTER", 20, "PACKET", "South Depot", start, end);

		// Safe quantity decrease when no commitments exist -> 200
		mockMvc.perform(put("/api/partner/offers/" + offerId)
				.header("Authorization", "Bearer " + verifiedPartnerToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content(buildOfferJson("Thermal Blanket Packs", "SHELTER", 15, "PACKET", "South Depot", start, end)))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.quantity").value(15))
			.andExpect(jsonPath("$.remainingQuantity").value(15));

		// Add commitments: 4 PROPOSED (reserved), 3 DELIVERED (verified delivered), 5 CANCELLED (excluded)
		AidNeed need = new AidNeed();
		need.setCreatedBy(coordinator);
		need.setCategory("SHELTER");
		need.setQuantity(new BigDecimal("20"));
		need.setUnit("PACKET");
		need.setUrgency(UrgencyLevel.HIGH);
		need.setArea("South Depot");
		need.setValidUntil(LocalDateTime.now().plusDays(4));
		need.setStatus(NeedStatus.OPEN);
		need = aidNeedRepo.save(need);

		ResourceOffer offerEntity = resourceOfferRepo.findById(offerId).orElseThrow();
		saveAllocation(need, offerEntity, "4.00", AllocationStatus.PROPOSED);
		saveAllocation(need, offerEntity, "3.00", AllocationStatus.FULFILLED);
		saveAllocation(need, offerEntity, "5.00", AllocationStatus.CANCELLED);

		// Verify remaining = 15 - 4 - 3 = 8 (cancelled excluded, delivered not double-counted)
		mockMvc.perform(get("/api/partner/offers/" + offerId)
				.header("Authorization", "Bearer " + verifiedPartnerToken))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.reservedQuantity").value(4))
			.andExpect(jsonPath("$.deliveredQuantity").value(3))
			.andExpect(jsonPath("$.remainingQuantity").value(8));

		// Reducing quantity below 7 (4+3) rejected -> 409
		mockMvc.perform(put("/api/partner/offers/" + offerId)
				.header("Authorization", "Bearer " + verifiedPartnerToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content(buildOfferJson("Thermal Blanket Packs", "SHELTER", 6, "PACKET", "South Depot", start, end)))
			.andExpect(status().isConflict());

		// Changing category/unit/area while commitments exist rejected -> 409
		mockMvc.perform(put("/api/partner/offers/" + offerId)
				.header("Authorization", "Bearer " + verifiedPartnerToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content(buildOfferJson("Thermal Blanket Packs", "CLOTHING", 15, "PACKET", "South Depot", start, end)))
			.andExpect(status().isConflict());

		// Increasing quantity to 25 succeeds and records OFFER_QUANTITY_UPDATED
		mockMvc.perform(put("/api/partner/offers/" + offerId)
				.header("Authorization", "Bearer " + verifiedPartnerToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content(buildOfferJson("Thermal Blanket Packs", "SHELTER", 25, "PACKET", "South Depot", start, end)))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.quantity").value(25))
			.andExpect(jsonPath("$.remainingQuantity").value(18));

		List<AuditEvent> events = auditEventRepo.findByEntityTypeAndEntityIdOrderByCreatedAtDescIdDesc("ResourceOffer", offerId);
		assertThat(events).extracting(AuditEvent::getAction).contains("OFFER_QUANTITY_UPDATED", "OFFER_UPDATED", "OFFER_CREATED");

		// Concurrent update conflict check
		ResourceOffer stale = resourceOfferRepo.findById(offerId).orElseThrow();
		ResourceOffer fresh = resourceOfferRepo.findById(offerId).orElseThrow();
		fresh.setDescription("Updated first");
		resourceOfferRepo.saveAndFlush(fresh);
		stale.setDescription("Updated concurrently");
		assertThatThrownBy(() -> resourceOfferRepo.saveAndFlush(stale))
			.isInstanceOf(ObjectOptimisticLockingFailureException.class);
	}

	@Test
	void withdrawalExpiryAndCoordinatorDiscoveryEnforceAllRules() throws Exception {
		LocalDateTime now = LocalDateTime.now();
		String activeStart = now.minusHours(2).withNano(0).format(ISO_FORMAT);
		String activeEnd = now.plusDays(4).withNano(0).format(ISO_FORMAT);
		String futureStart = now.plusDays(2).withNano(0).format(ISO_FORMAT);
		String futureEnd = now.plusDays(6).withNano(0).format(ISO_FORMAT);

		long activeOfferId = publishOfferViaApi(verifiedPartnerToken, "Active Water", "WATER", 50, "LITRE", "North Hub", activeStart, activeEnd);
		long upcomingOfferId = publishOfferViaApi(verifiedPartnerToken, "Upcoming Hygiene", "HYGIENE", 30, "KIT", "North Hub", futureStart, futureEnd);
		long withdrawOfferId = publishOfferViaApi(verifiedPartnerToken, "Extra Clothing", "CLOTHING", 20, "BOX", "West Hub", activeStart, activeEnd);

		// Withdrawal without reason fails -> 400
		mockMvc.perform(patch("/api/partner/offers/" + withdrawOfferId + "/withdraw")
				.header("Authorization", "Bearer " + verifiedPartnerToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"reason\":\"  \"}"))
			.andExpect(status().isBadRequest());

		// Valid withdrawal -> 200 WITHDRAWN, repeated withdrawal -> 409, edit withdrawn -> 409
		mockMvc.perform(patch("/api/partner/offers/" + withdrawOfferId + "/withdraw")
				.header("Authorization", "Bearer " + verifiedPartnerToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"reason\":\"Needed by local clinic\"}"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.status").value("WITHDRAWN"));

		mockMvc.perform(patch("/api/partner/offers/" + withdrawOfferId + "/withdraw")
				.header("Authorization", "Bearer " + verifiedPartnerToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"reason\":\"Repeat\"}"))
			.andExpect(status().isConflict());

		mockMvc.perform(put("/api/partner/offers/" + withdrawOfferId)
				.header("Authorization", "Bearer " + verifiedPartnerToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content(buildOfferJson("Extra Clothing", "CLOTHING", 25, "BOX", "West Hub", activeStart, activeEnd)))
			.andExpect(status().isConflict());

		// Create overdue offer and withdrawn offer with past deadline directly for expiry check
		ResourceOffer overdueOffer = createOfferEntity(verifiedOrg, "Expired Food", OfferStatus.AVAILABLE, now.minusDays(2), now.minusMinutes(10));
		ResourceOffer unverifiedOrgOffer = createOfferEntity(
			partnerRepo.findByUserId(pendingPartnerUser.getId()).orElseThrow(),
			"Pending Org Water", OfferStatus.AVAILABLE, now.minusHours(1), now.plusDays(2)
		);

		// Eligibility checks
		assertThat(resourceOfferService.isOfferEligibleForMatching(activeOfferId)).isTrue();
		assertThat(resourceOfferService.isOfferEligibleForMatching(upcomingOfferId)).isFalse();
		assertThat(resourceOfferService.isOfferEligibleForMatching(withdrawOfferId)).isFalse();
		assertThat(resourceOfferService.isOfferEligibleForMatching(overdueOffer.getId())).isFalse();
		assertThat(resourceOfferService.isOfferEligibleForMatching(unverifiedOrgOffer.getId())).isFalse();
		assertThatThrownBy(() -> resourceOfferService.requireEligibleOffer(overdueOffer.getId()))
			.isInstanceOf(ConflictException.class);

		// Coordinator default discovery includes ONLY currently active, eligible, verified-org offers
		mockMvc.perform(get("/api/coordinator/offers")
				.header("Authorization", "Bearer " + coordToken))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.totalElements").value(1))
			.andExpect(jsonPath("$.content[0].id").value(activeOfferId));

		// Run expiry job -> expires overdueOffer only, leaves withdrawn untouched, idempotent on second run
		assertThat(resourceOfferExpiryService.expireOverdueOffers()).isEqualTo(1);
		assertThat(resourceOfferExpiryService.expireOverdueOffers()).isZero();
		assertThat(resourceOfferRepo.findById(overdueOffer.getId()).orElseThrow().getStatus()).isEqualTo(OfferStatus.EXPIRED);
		assertThat(resourceOfferRepo.findById(withdrawOfferId).orElseThrow().getStatus()).isEqualTo(OfferStatus.WITHDRAWN);

		List<AuditEvent> expiredEvents = auditEventRepo.findByEntityTypeAndEntityIdOrderByCreatedAtDescIdDesc(
			"ResourceOffer", overdueOffer.getId()
		);
		assertThat(expiredEvents).hasSize(1);
		assertThat(expiredEvents.get(0).getAction()).isEqualTo("OFFER_EXPIRED");
		assertThat(expiredEvents.get(0).getActor()).isNull();

		// Coordinator history filter & search
		mockMvc.perform(get("/api/coordinator/offers")
				.header("Authorization", "Bearer " + coordToken)
				.param("includeInactive", "true")
				.param("search", "Verified Relief"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.totalElements").value(4));

		mockMvc.perform(get("/api/coordinator/offers/" + activeOfferId)
				.header("Authorization", "Bearer " + coordToken))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.partnerName").value("Verified Relief Org"))
			.andExpect(jsonPath("$.partnerVerificationStatus").value("VERIFIED"));

		// Coordinator cannot modify partner offers -> 403
		mockMvc.perform(put("/api/partner/offers/" + activeOfferId)
				.header("Authorization", "Bearer " + coordToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content(buildOfferJson("Tampered", "WATER", 50, "LITRE", "North Hub", activeStart, activeEnd)))
			.andExpect(status().isForbidden());
	}

	private long publishOfferViaApi(
			String token,
			String name,
			String cat,
			double qty,
			String unit,
			String area,
			String from,
			String until) throws Exception {
		MvcResult res = mockMvc.perform(post("/api/partner/offers")
				.header("Authorization", "Bearer " + token)
				.contentType(MediaType.APPLICATION_JSON)
				.content(buildOfferJson(name, cat, qty, unit, area, from, until)))
			.andExpect(status().isCreated())
			.andReturn();
		return objectMapper.readTree(res.getResponse().getContentAsString()).get("id").asLong();
	}

	private String buildOfferJson(
			String name,
			String cat,
			double qty,
			String unit,
			String area,
			String from,
			String until) throws Exception {
		return objectMapper.writeValueAsString(Map.of(
			"resourceName", name,
			"category", cat,
			"quantity", qty,
			"unit", unit,
			"area", area,
			"description", "Humanitarian supply",
			"availableFrom", from,
			"availableUntil", until
		));
	}

	private ResourceOffer createOfferEntity(
			PartnerOrganization org,
			String name,
			OfferStatus status,
			LocalDateTime from,
			LocalDateTime until) {
		ResourceOffer offer = new ResourceOffer();
		offer.setPartner(org);
		offer.setResourceName(name);
		offer.setCategory("FOOD");
		offer.setQuantity(new BigDecimal("10.00"));
		offer.setUnit("KG");
		offer.setArea("Test Area");
		offer.setAvailableFrom(from);
		offer.setAvailableUntil(until);
		offer.setStatus(status);
		return resourceOfferRepo.saveAndFlush(offer);
	}

	private void saveAllocation(AidNeed need, ResourceOffer offer, String qty, AllocationStatus status) {
		Allocation alloc = new Allocation();
		alloc.setNeed(need);
		alloc.setOffer(offer);
		alloc.setAllocatedQty(new BigDecimal(qty));
		alloc.setCreatedBy(coordinator);
		alloc.setStatus(status);
		allocationRepo.saveAndFlush(alloc);
	}

	private PartnerOrganization createOrg(User owner, String name, VerificationStatus status) {
		PartnerOrganization org = new PartnerOrganization();
		org.setUser(owner);
		org.setName(name);
		org.setType("NGO");
		org.setContactPerson("Rep");
		org.setContactNumber("9876543210");
		org.setServiceArea("Central Zone");
		org.setVerificationStatus(status);
		return partnerRepo.save(org);
	}

	private User createUser(String name, String email, String rawPassword, Role role) {
		User user = new User();
		user.setName(name);
		user.setEmail(email);
		user.setPasswordHash(passwordEncoder.encode(rawPassword));
		user.setRole(role);
		if (role == Role.COORDINATOR) {
			user.setAssignedAreaList(List.of("Harbor Warehouse", "Central Zone", "North Zone"));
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
