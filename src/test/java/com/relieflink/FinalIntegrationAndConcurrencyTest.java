package com.relieflink;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.relieflink.dto.AllocationCancellationRequest;
import com.relieflink.dto.AllocationRequest;
import com.relieflink.dto.DispatchRequest;
import com.relieflink.dto.QuantitySummaryDTO;
import com.relieflink.dto.ResourceOfferRequest;
import com.relieflink.models.AidNeed;
import com.relieflink.models.Allocation;
import com.relieflink.models.AllocationStatus;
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
import com.relieflink.services.AllocationService;
import com.relieflink.services.DispatchService;
import com.relieflink.services.QuantityAccountingService;
import com.relieflink.services.ResourceOfferService;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class FinalIntegrationAndConcurrencyTest {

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
	private AllocationRepo allocationRepo;

	@Autowired
	private DispatchTaskRepo dispatchTaskRepo;

	@Autowired
	private DeliveryProofRepo deliveryProofRepo;

	@Autowired
	private AuditEventRepo auditEventRepo;

	@Autowired
	private NotificationRepo notificationRepo;

	@Autowired
	private PasswordEncoder passwordEncoder;

	@Autowired
	private AllocationService allocationService;

	@Autowired
	private DispatchService dispatchService;

	@Autowired
	private ResourceOfferService resourceOfferService;

	@Autowired
	private QuantityAccountingService quantityAccountingService;

	private final ObjectMapper objectMapper = new ObjectMapper();
	private static final DateTimeFormatter ISO = DateTimeFormatter.ISO_LOCAL_DATE_TIME;

	private User coordinator;

	@BeforeEach
	void setUp() {
		notificationRepo.deleteAllInBatch();
		deliveryProofRepo.deleteAllInBatch();
		dispatchTaskRepo.deleteAllInBatch();
		allocationRepo.deleteAllInBatch();
		aidNeedRepo.deleteAllInBatch();
		resourceOfferRepo.deleteAllInBatch();
		auditEventRepo.deleteAllInBatch();
		partnerRepo.deleteAllInBatch();
		userRepo.deleteAllInBatch();

		coordinator = new User();
		coordinator.setName("Demo Coordinator");
		coordinator.setEmail("demo.coord@relieflink.org");
		coordinator.setPasswordHash(passwordEncoder.encode("CoordDemo123!"));
		coordinator.setRole(Role.COORDINATOR);
		coordinator.setAssignedAreaList(java.util.List.of("Demonstration Area A", "Central Hub"));
		coordinator = userRepo.saveAndFlush(coordinator);

		User adminUser = new User();
		adminUser.setName("Demo Admin");
		adminUser.setEmail("demo.admin@relieflink.org");
		adminUser.setPasswordHash(passwordEncoder.encode("AdminDemo123!"));
		adminUser.setRole(Role.ADMIN);
		userRepo.saveAndFlush(adminUser);
	}

	@Test
	void completeModule12DemonstrationWorkflowRunsEndToEndWithAccurateAccountingDashboardsReportsNotificationsAndAudit()
			throws Exception {
		// Step 1: Register partner and volunteer via public endpoints, verify coordinator blocked publicly
		mockMvc.perform(post("/api/auth/register")
				.contentType(MediaType.APPLICATION_JSON)
				.content(objectMapper.writeValueAsString(Map.of(
					"name", "Rogue Admin",
					"email", "rogue@relieflink.org",
					"password", "StrongPass123!",
					"role", "COORDINATOR"
				))))
			.andExpect(status().isForbidden());

		mockMvc.perform(post("/api/auth/register")
				.contentType(MediaType.APPLICATION_JSON)
				.content(objectMapper.writeValueAsString(Map.of(
					"name", "Demo Partner Rep",
					"email", "demo.partner@relieflink.org",
					"password", "PartnerDemo123!",
					"role", "PARTNER"
				))))
			.andExpect(status().isCreated());

		mockMvc.perform(post("/api/auth/register")
				.contentType(MediaType.APPLICATION_JSON)
				.content(objectMapper.writeValueAsString(Map.of(
					"name", "Demo Volunteer",
					"email", "demo.volunteer@relieflink.org",
					"password", "VolunteerDemo123!",
					"role", "VOLUNTEER"
				))))
			.andExpect(status().isCreated());

		String adminToken = login("demo.admin@relieflink.org", "AdminDemo123!");
		String coordToken = login("demo.coord@relieflink.org", "CoordDemo123!");
		String partnerToken = login("demo.partner@relieflink.org", "PartnerDemo123!");
		String volunteerToken = login("demo.volunteer@relieflink.org", "VolunteerDemo123!");
		long volunteerId = userRepo.findByEmail("demo.volunteer@relieflink.org").orElseThrow().getId();

		// Step 2: Partner registers org -> Coordinator approves -> Partner sees PARTNER_VERIFIED notification
		long orgId = readId(mockMvc.perform(post("/api/partners")
				.header("Authorization", "Bearer " + partnerToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content(objectMapper.writeValueAsString(Map.of(
					"name", "Demo Hope NGO",
					"type", "NGO",
					"contactPerson", "Asha Menon",
					"contactNumber", "9876543210",
					"serviceArea", "Demonstration Area A"
				))))
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.verificationStatus").value("PENDING"))
			.andReturn());

		mockMvc.perform(patch("/api/admin/partners/" + orgId + "/approve")
				.header("Authorization", "Bearer " + adminToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"remarks\":\"Verified for demo\"}"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.verificationStatus").value("VERIFIED"));

		mockMvc.perform(get("/api/notifications")
				.header("Authorization", "Bearer " + partnerToken))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.content[*].type", hasItem("PARTNER_VERIFIED")));

		// Step 3: Create & verify 100 KG FOOD need ("Rice", "Demonstration Area A")
		LocalDateTime now = LocalDateTime.now().withNano(0);
		long needId = readId(mockMvc.perform(post("/api/coordinator/needs")
				.header("Authorization", "Bearer " + coordToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content(objectMapper.writeValueAsString(Map.of(
					"category", "FOOD",
					"quantity", 100,
					"unit", "KG",
					"urgency", "HIGH",
					"area", "Demonstration Area A",
					"householdSizeBand", "3-5",
					"description", "Rice for community distribution",
					"validUntil", now.plusDays(10).format(ISO)
				))))
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.status").value("PENDING"))
			.andReturn());

		mockMvc.perform(patch("/api/coordinator/needs/" + needId + "/verify")
				.header("Authorization", "Bearer " + coordToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"remarks\":\"Verified community need\"}"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.status").value("OPEN"));

		// Step 4: Verified partner publishes 150 KG Rice offer
		long offerId = readId(mockMvc.perform(post("/api/partner/offers")
				.header("Authorization", "Bearer " + partnerToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content(objectMapper.writeValueAsString(Map.of(
					"resourceName", "Rice",
					"category", "FOOD",
					"quantity", 150,
					"unit", "KG",
					"area", "Demonstration Area A",
					"description", "Clean Rice stock",
					"availableFrom", now.minusHours(2).format(ISO),
					"availableUntil", now.plusDays(10).format(ISO)
				))))
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.status").value("AVAILABLE"))
			.andReturn());

		// Step 5: Match need & offer, allocate first 60 KG
		mockMvc.perform(get("/api/coordinator/matching/needs/" + needId + "/offers")
				.header("Authorization", "Bearer " + coordToken))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.content[0].id").value(offerId))
			.andExpect(jsonPath("$.content[0].maxAllocatableQuantity").value(100));

		long alloc1Id = readId(mockMvc.perform(post("/api/coordinator/allocations")
				.header("Authorization", "Bearer " + coordToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content(objectMapper.writeValueAsString(Map.of(
					"needId", needId,
					"offerId", offerId,
					"allocatedQty", 60,
					"requestId", "demo-step-5-alloc-60"
				))))
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.allocatedQty").value(60))
			.andExpect(jsonPath("$.status").value("RESERVED"))
			.andReturn());

		mockMvc.perform(get("/api/coordinator/needs/" + needId)
				.header("Authorization", "Bearer " + coordToken))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.quantity").value(100))
			.andExpect(jsonPath("$.allocatedQuantity").value(60))
			.andExpect(jsonPath("$.verifiedDeliveredQuantity").value(0))
			.andExpect(jsonPath("$.remainingUnfulfilledQuantity").value(100))
			.andExpect(jsonPath("$.remainingQuantity").value(40));

		mockMvc.perform(get("/api/partner/offers/" + offerId)
				.header("Authorization", "Bearer " + partnerToken))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.remainingQuantity").value(90));

		// Step 6: Assign volunteer to first dispatch task
		long dispatch1Id = readId(mockMvc.perform(post("/api/coordinator/dispatch")
				.header("Authorization", "Bearer " + coordToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content(objectMapper.writeValueAsString(Map.of(
					"allocationId", alloc1Id,
					"volunteerId", volunteerId,
					"plannedPickupAt", now.plusHours(1).format(ISO),
					"plannedDeliveryAt", now.plusHours(5).format(ISO),
					"remarks", "First rice dispatch"
				))))
			.andExpect(status().isCreated())
			.andReturn());

		mockMvc.perform(get("/api/notifications")
				.header("Authorization", "Bearer " + volunteerToken))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.content[*].type", hasItem("TASK_ASSIGNED")));

		// Step 7: Volunteer accepts, picks up, delivers 60 KG — verified fulfilment still 0 before ack
		mockMvc.perform(patch("/api/volunteer/tasks/" + dispatch1Id + "/accept")
				.header("Authorization", "Bearer " + volunteerToken))
			.andExpect(status().isOk());
		mockMvc.perform(patch("/api/volunteer/tasks/" + dispatch1Id + "/pickup")
				.header("Authorization", "Bearer " + volunteerToken))
			.andExpect(status().isOk());
		mockMvc.perform(patch("/api/volunteer/tasks/" + dispatch1Id + "/deliver")
				.header("Authorization", "Bearer " + volunteerToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"deliveredQty\":60,\"remarks\":\"First batch delivered\"}"))
			.andExpect(status().isOk());

		mockMvc.perform(get("/api/coordinator/needs/" + needId)
				.header("Authorization", "Bearer " + coordToken))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.verifiedDeliveredQuantity").value(0))
			.andExpect(jsonPath("$.status").value("OPEN"));

		// Step 8: Generate ack code & verify 60 KG -> PARTIALLY_FULFILLED (60%)
		String ackCode1 = objectMapper.readTree(
			mockMvc.perform(post("/api/coordinator/dispatch/" + dispatch1Id + "/acknowledgement-code")
					.header("Authorization", "Bearer " + coordToken))
				.andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString()
		).get("acknowledgementCode").asText();

		mockMvc.perform(post("/api/volunteer/tasks/" + dispatch1Id + "/acknowledge")
				.header("Authorization", "Bearer " + volunteerToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content(objectMapper.writeValueAsString(Map.of("acknowledgementCode", ackCode1))))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.dispatchStatus").value("CONFIRMED"))
			.andExpect(jsonPath("$.allocationStatus").value("FULFILLED"))
			.andExpect(jsonPath("$.needFulfilment.verifiedDeliveredQuantity").value(60))
			.andExpect(jsonPath("$.needFulfilment.activeReservedQuantity").value(0))
			.andExpect(jsonPath("$.needFulfilment.remainingUnfulfilledQuantity").value(40))
			.andExpect(jsonPath("$.needFulfilment.remainingAllocatableQuantity").value(40))
			.andExpect(jsonPath("$.needFulfilment.fulfilmentStatus").value("PARTIALLY_FULFILLED"));

		mockMvc.perform(get("/api/partner/offers/" + offerId)
				.header("Authorization", "Bearer " + partnerToken))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.remainingQuantity").value(90));

		// Step 9 & 10: Allocate remaining 40 KG, dispatch, execute, verify -> 100 KG FULFILLED, 50 KG offer left
		long alloc2Id = readId(mockMvc.perform(post("/api/coordinator/allocations")
				.header("Authorization", "Bearer " + coordToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content(objectMapper.writeValueAsString(Map.of(
					"needId", needId,
					"offerId", offerId,
					"allocatedQty", 40,
					"requestId", "demo-step-9-alloc-40"
				))))
			.andExpect(status().isCreated())
			.andReturn());

		long dispatch2Id = readId(mockMvc.perform(post("/api/coordinator/dispatch")
				.header("Authorization", "Bearer " + coordToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content(objectMapper.writeValueAsString(Map.of(
					"allocationId", alloc2Id,
					"volunteerId", volunteerId,
					"plannedPickupAt", now.plusHours(6).format(ISO),
					"plannedDeliveryAt", now.plusHours(10).format(ISO),
					"remarks", "Final rice dispatch"
				))))
			.andExpect(status().isCreated())
			.andReturn());

		mockMvc.perform(patch("/api/volunteer/tasks/" + dispatch2Id + "/accept")
				.header("Authorization", "Bearer " + volunteerToken))
			.andExpect(status().isOk());
		mockMvc.perform(patch("/api/volunteer/tasks/" + dispatch2Id + "/pickup")
				.header("Authorization", "Bearer " + volunteerToken))
			.andExpect(status().isOk());
		mockMvc.perform(patch("/api/volunteer/tasks/" + dispatch2Id + "/deliver")
				.header("Authorization", "Bearer " + volunteerToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"deliveredQty\":40,\"remarks\":\"Remaining 40 KG delivered\"}"))
			.andExpect(status().isOk());

		String ackCode2 = objectMapper.readTree(
			mockMvc.perform(post("/api/coordinator/dispatch/" + dispatch2Id + "/acknowledgement-code")
					.header("Authorization", "Bearer " + coordToken))
				.andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString()
		).get("acknowledgementCode").asText();

		mockMvc.perform(post("/api/volunteer/tasks/" + dispatch2Id + "/acknowledge")
				.header("Authorization", "Bearer " + volunteerToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content(objectMapper.writeValueAsString(Map.of("acknowledgementCode", ackCode2))))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.needFulfilment.verifiedDeliveredQuantity").value(100))
			.andExpect(jsonPath("$.needFulfilment.remainingUnfulfilledQuantity").value(0))
			.andExpect(jsonPath("$.needFulfilment.remainingAllocatableQuantity").value(0))
			.andExpect(jsonPath("$.needFulfilment.activeReservedQuantity").value(0))
			.andExpect(jsonPath("$.needFulfilment.fulfilmentStatus").value("FULFILLED"));

		// Step 11: Verify Coordinator, Partner, Volunteer Dashboards & Reports
		mockMvc.perform(get("/api/coordinator/dashboard")
				.header("Authorization", "Bearer " + coordToken))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.fulfilledNeeds").value(1))
			.andExpect(jsonPath("$.verifiedDeliveries").value(2))
			.andExpect(jsonPath("$.activeAllocations").value(0));

		mockMvc.perform(get("/api/partner/dashboard")
				.header("Authorization", "Bearer " + partnerToken))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.verifiedDeliveries").value(2))
			.andExpect(jsonPath("$.resourceContributionSummaries[0].offeredQuantity").value(150))
			.andExpect(jsonPath("$.resourceContributionSummaries[0].verifiedDeliveredQuantity").value(100))
			.andExpect(jsonPath("$.resourceContributionSummaries[0].remainingUncommittedQuantity").value(50));

		mockMvc.perform(get("/api/volunteer/dashboard")
				.header("Authorization", "Bearer " + volunteerToken))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.verifiedDeliveries").value(2));

		mockMvc.perform(get("/api/reports/overview")
				.header("Authorization", "Bearer " + coordToken))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.fullyFulfilledNeedRate").value(100.0))
			.andExpect(jsonPath("$.verifiedDeliveryCount").value(2));

		mockMvc.perform(get("/api/reports/categories")
				.header("Authorization", "Bearer " + coordToken))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.content[0].category").value("FOOD"))
			.andExpect(jsonPath("$.content[0].unitSummaries[0].verifiedDeliveredQuantity").value(100));

		mockMvc.perform(get("/api/reports/impact")
				.header("Authorization", "Bearer " + coordToken))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.disclaimerLabel").isNotEmpty());

		// Step 12: Notifications & Audit History & CSV Exports
		mockMvc.perform(get("/api/notifications")
				.header("Authorization", "Bearer " + coordToken)
				.param("size", "50"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.content[*].type", hasItem("NEED_FULFILLED")))
			.andExpect(jsonPath("$.content[*].type", hasItem("DELIVERY_VERIFIED")));

		mockMvc.perform(patch("/api/notifications/read-all")
				.header("Authorization", "Bearer " + partnerToken))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.unreadCount").value(0));

		mockMvc.perform(get("/api/admin/audit")
				.header("Authorization", "Bearer " + adminToken)
				.param("size", "50"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.content[*].action", hasItem("USER_REGISTERED")))
			.andExpect(jsonPath("$.content[*].action", hasItem("PARTNER_VERIFIED")))
			.andExpect(jsonPath("$.content[*].action", hasItem("NEED_FULFILLED")));

		String auditCsv = new String(
			mockMvc.perform(get("/api/admin/audit/export")
					.header("Authorization", "Bearer " + adminToken))
				.andExpect(status().isOk())
				.andReturn().getResponse().getContentAsByteArray(),
			StandardCharsets.UTF_8
		);
		assertThat(auditCsv).contains("PARTNER_VERIFIED", "NEED_FULFILLED", "DELIVERY_CONFIRMED");
		assertThat(auditCsv).doesNotContain(ackCode1, ackCode2, "passwordHash");
	}

	@Test
	void concurrentOfferReductionAndDispatchVsCancellationPreserveConsistentMySqlState() throws Exception {
		LocalDateTime now = LocalDateTime.now().withNano(0);
		User partnerUser = new User();
		partnerUser.setName("Concurrency Partner");
		partnerUser.setEmail("conc.partner@relieflink.org");
		partnerUser.setPasswordHash(passwordEncoder.encode("PartnerConc123!"));
		partnerUser.setRole(Role.PARTNER);
		partnerUser = userRepo.saveAndFlush(partnerUser);

		User volunteerUser = new User();
		volunteerUser.setName("Concurrency Volunteer");
		volunteerUser.setEmail("conc.vol@relieflink.org");
		volunteerUser.setPasswordHash(passwordEncoder.encode("VolunteerConc123!"));
		volunteerUser.setRole(Role.VOLUNTEER);
		volunteerUser = userRepo.saveAndFlush(volunteerUser);

		PartnerOrganization org = new PartnerOrganization();
		org.setUser(partnerUser);
		org.setName("Concurrent Relief Org");
		org.setType("NGO");
		org.setContactPerson("Kiran");
		org.setContactNumber("9876500001");
		org.setServiceArea("Central Hub");
		org.setVerificationStatus(VerificationStatus.VERIFIED);
		org = partnerRepo.saveAndFlush(org);

		AidNeed need = new AidNeed();
		need.setCreatedBy(coordinator);
		need.setCategory("FOOD");
		need.setQuantity(new BigDecimal("100.00"));
		need.setUnit("KG");
		need.setUrgency(UrgencyLevel.HIGH);
		need.setArea("Central Hub");
		need.setHouseholdSizeBand("3-5");
		need.setDescription("Race test need");
		need.setValidUntil(now.plusDays(7));
		need.setStatus(NeedStatus.OPEN);
		need.setVerifiedBy(coordinator);
		need.setVerifiedAt(now.minusHours(1));
		need = aidNeedRepo.saveAndFlush(need);

		ResourceOffer offer = new ResourceOffer();
		offer.setPartner(org);
		offer.setResourceName("Wheat Bags");
		offer.setCategory("FOOD");
		offer.setQuantity(new BigDecimal("100.00"));
		offer.setUnit("KG");
		offer.setArea("Central Hub");
		offer.setDescription("Offer for race scenario C");
		offer.setAvailableFrom(now.minusHours(2));
		offer.setAvailableUntil(now.plusDays(7));
		offer.setStatus(OfferStatus.PARTIALLY_ALLOCATED);
		offer = resourceOfferRepo.saveAndFlush(offer);

		// Existing 40 KG allocation leaves 60 KG available out of 100 KG
		Allocation baselineAlloc = new Allocation();
		baselineAlloc.setNeed(need);
		baselineAlloc.setOffer(offer);
		baselineAlloc.setAllocatedQty(new BigDecimal("40.00"));
		baselineAlloc.setCreatedBy(coordinator);
		baselineAlloc.setStatus(AllocationStatus.RESERVED);
		baselineAlloc = allocationRepo.saveAndFlush(baselineAlloc);

		// Scenario C: Thread 1 allocates 50 KG (committed=90), Thread 2 reduces offer quantity 100 -> 60 KG
		final long needId = need.getId();
		final long offerId = offer.getId();
		final String coordEmail = coordinator.getEmail();
		final String partnerEmail = partnerUser.getEmail();
		final LocalDateTime from = offer.getAvailableFrom();
		final LocalDateTime until = offer.getAvailableUntil();

		ExecutorService pool = Executors.newFixedThreadPool(2);
		CountDownLatch gateC = new CountDownLatch(1);
		Callable<Boolean> allocate50 = () -> {
			gateC.await();
			try {
				AllocationRequest req = new AllocationRequest();
				req.setNeedId(needId);
				req.setOfferId(offerId);
				req.setAllocatedQty(new BigDecimal("50"));
				req.setRequestId("race-c-alloc-50");
				allocationService.createAllocation(coordEmail, req);
				return true;
			} catch (RuntimeException ex) {
				return false;
			}
		};
		Callable<Boolean> reduceTo60 = () -> {
			gateC.await();
			try {
				ResourceOfferRequest req = new ResourceOfferRequest();
				req.setResourceName("Wheat Bags");
				req.setCategory("FOOD");
				req.setQuantity(new BigDecimal("60"));
				req.setUnit("KG");
				req.setArea("Central Hub");
				req.setDescription("Reduced quantity");
				req.setAvailableFrom(from);
				req.setAvailableUntil(until);
				resourceOfferService.updateOffer(partnerEmail, offerId, req);
				return true;
			} catch (RuntimeException ex) {
				return false;
			}
		};

		Future<Boolean> c1 = pool.submit(allocate50);
		Future<Boolean> c2 = pool.submit(reduceTo60);
		gateC.countDown();
		boolean c1Ok = c1.get();
		boolean c2Ok = c2.get();
		assertThat(c1Ok && c2Ok).isFalse();

		ResourceOffer reloadedOffer = resourceOfferRepo.findById(offerId).orElseThrow();
		QuantitySummaryDTO offerSummary = quantityAccountingService.getOfferQuantitySummary(reloadedOffer);
		assertThat(offerSummary.getRemainingAllocatableQuantity()).isGreaterThanOrEqualTo(BigDecimal.ZERO);
		assertThat(offerSummary.getActiveReservedQuantity()).isLessThanOrEqualTo(reloadedOffer.getQuantity());

		// Scenario E: Concurrent dispatch creation vs allocation cancellation on baselineAlloc
		final long targetAllocId = baselineAlloc.getId();
		final long volunteerId = volunteerUser.getId();
		CountDownLatch gateE = new CountDownLatch(1);
		Callable<Boolean> createDispatch = () -> {
			gateE.await();
			try {
				DispatchRequest req = new DispatchRequest();
				req.setAllocationId(targetAllocId);
				req.setVolunteerId(volunteerId);
				req.setPlannedPickupAt(now.plusHours(1));
				req.setPlannedDeliveryAt(now.plusHours(4));
				req.setRemarks("Race E dispatch");
				dispatchService.createDispatch(coordEmail, req);
				return true;
			} catch (RuntimeException ex) {
				return false;
			}
		};
		Callable<Boolean> cancelAlloc = () -> {
			gateE.await();
			try {
				AllocationCancellationRequest req = new AllocationCancellationRequest();
				req.setReason("Race E cancel");
				allocationService.cancelAllocation(targetAllocId, coordEmail, req);
				return true;
			} catch (RuntimeException ex) {
				return false;
			}
		};

		Future<Boolean> e1 = pool.submit(createDispatch);
		Future<Boolean> e2 = pool.submit(cancelAlloc);
		gateE.countDown();
		boolean e1Ok = e1.get();
		boolean e2Ok = e2.get();
		pool.shutdown();

		// Strictly mutually exclusive: never both DISPATCHED and CANCELLED
		assertThat(e1Ok ^ e2Ok).isTrue();
		Allocation reloadedAlloc = allocationRepo.findById(targetAllocId).orElseThrow();
		boolean hasActiveDispatch = dispatchTaskRepo.existsActiveDispatchByAllocationId(targetAllocId);
		if (e1Ok) {
			assertThat(reloadedAlloc.getStatus()).isEqualTo(AllocationStatus.DISPATCHED);
			assertThat(hasActiveDispatch).isTrue();
		} else {
			assertThat(reloadedAlloc.getStatus()).isEqualTo(AllocationStatus.CANCELLED);
			assertThat(hasActiveDispatch).isFalse();
		}
	}

	private String login(String email, String password) throws Exception {
		MvcResult res = mockMvc.perform(post("/api/auth/login")
				.contentType(MediaType.APPLICATION_JSON)
				.content(objectMapper.writeValueAsString(Map.of("email", email, "password", password))))
			.andExpect(status().isOk())
			.andReturn();
		JsonNode node = objectMapper.readTree(res.getResponse().getContentAsString());
		return node.get("token").asText();
	}

	private long readId(MvcResult result) throws Exception {
		return objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
	}
}
