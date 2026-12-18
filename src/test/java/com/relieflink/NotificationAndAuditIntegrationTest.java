package com.relieflink;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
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
import org.springframework.test.util.AopTestUtils;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.relieflink.models.AidNeed;
import com.relieflink.models.Allocation;
import com.relieflink.models.AllocationStatus;
import com.relieflink.models.AuditEvent;
import com.relieflink.models.DeliveryProof;
import com.relieflink.models.DeliveryVerificationStatus;
import com.relieflink.models.DispatchStatus;
import com.relieflink.models.DispatchTask;
import com.relieflink.models.NeedStatus;
import com.relieflink.models.Notification;
import com.relieflink.models.NotificationSeverity;
import com.relieflink.models.NotificationType;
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
import com.relieflink.services.AuditService;
import com.relieflink.services.NeedExpiryService;
import com.relieflink.services.NotificationScheduler;
import com.relieflink.services.NotificationService;
import com.relieflink.services.ResourceOfferExpiryService;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class NotificationAndAuditIntegrationTest {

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
	private NotificationScheduler notificationScheduler;

	@Autowired
	private NotificationService notificationService;

	@Autowired
	private NeedExpiryService needExpiryService;

	@Autowired
	private ResourceOfferExpiryService resourceOfferExpiryService;

	@Autowired
	private AuditService auditService;

	private final ObjectMapper objectMapper = new ObjectMapper();
	private static final DateTimeFormatter ISO = DateTimeFormatter.ISO_LOCAL_DATE_TIME;

	private User adminUser;
	private User coordinator;
	private User partnerUserA;
	private User partnerUserB;
	private User volunteerA;
	private User volunteerB;

	private String adminToken;
	private String coordToken;
	private String partnerAToken;
	private String partnerBToken;
	private String volAToken;
	private String volBToken;

	@BeforeEach
	void setUp() throws Exception {
		notificationRepo.deleteAllInBatch();
		deliveryProofRepo.deleteAllInBatch();
		dispatchTaskRepo.deleteAllInBatch();
		allocationRepo.deleteAllInBatch();
		aidNeedRepo.deleteAllInBatch();
		resourceOfferRepo.deleteAllInBatch();
		auditEventRepo.deleteAllInBatch();
		partnerRepo.deleteAllInBatch();
		userRepo.deleteAllInBatch();

		adminUser = createUser("Platform Admin", "admin.m11@relieflink.org", "Pass@1234", Role.ADMIN);
		coordinator = createUser("Field Coordinator", "coord.m11@relieflink.org", "Pass@1234", Role.COORDINATOR);
		partnerUserA = createUser("Partner Alpha", "partnera.m11@relieflink.org", "Pass@1234", Role.PARTNER);
		partnerUserB = createUser("Partner Beta", "partnerb.m11@relieflink.org", "Pass@1234", Role.PARTNER);
		volunteerA = createUser("Volunteer Alpha", "vola.m11@relieflink.org", "Pass@1234", Role.VOLUNTEER);
		volunteerB = createUser("Volunteer Beta", "volb.m11@relieflink.org", "Pass@1234", Role.VOLUNTEER);

		adminToken = login("admin.m11@relieflink.org", "Pass@1234");
		coordToken = login("coord.m11@relieflink.org", "Pass@1234");
		partnerAToken = login("partnera.m11@relieflink.org", "Pass@1234");
		partnerBToken = login("partnerb.m11@relieflink.org", "Pass@1234");
		volAToken = login("vola.m11@relieflink.org", "Pass@1234");
		volBToken = login("volb.m11@relieflink.org", "Pass@1234");
	}

	@Test
	void eventNotificationsLifecycleIsolationAndReadWorkflowWork() throws Exception {
		// 1. Public registration records USER_REGISTERED audit safely without exposing secrets
		mockMvc.perform(post("/api/auth/register")
				.contentType(MediaType.APPLICATION_JSON)
				.content(objectMapper.writeValueAsString(Map.of(
					"name", "Gamma Volunteer",
					"email", "gamma.m11@relieflink.org",
					"password", "StrongPass@123",
					"role", "VOLUNTEER"
				))))
			.andExpect(status().isCreated());
		assertThat(auditEventRepo.findAll().stream().anyMatch(e -> "USER_REGISTERED".equals(e.getAction()))).isTrue();

		// 2. Partner A registers org -> coordinators notified; Coordinator verifies -> Partner A notified
		MvcResult orgRes = mockMvc.perform(post("/api/partners")
				.header("Authorization", "Bearer " + partnerAToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content(objectMapper.writeValueAsString(Map.of(
					"name", "Alpha Aid Org",
					"type", "NGO",
					"contactPerson", "Asha",
					"contactNumber", "9876543210",
					"serviceArea", "North Ward"
				))))
			.andExpect(status().isCreated())
			.andReturn();
		long orgAId = objectMapper.readTree(orgRes.getResponse().getContentAsString()).get("id").asLong();

		// Failed duplicate registration must rollback and NOT create duplicate notifications
		long adminNotifsBeforeFail = notificationRepo.countByRecipientId(adminUser.getId());
		mockMvc.perform(post("/api/partners")
				.header("Authorization", "Bearer " + partnerAToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content(objectMapper.writeValueAsString(Map.of(
					"name", "Duplicate Org",
					"type", "NGO",
					"contactPerson", "Asha",
					"contactNumber", "9876543210",
					"serviceArea", "North Ward"
				))))
			.andExpect(status().isConflict());
		assertThat(notificationRepo.countByRecipientId(adminUser.getId())).isEqualTo(adminNotifsBeforeFail);

		mockMvc.perform(patch("/api/admin/partners/" + orgAId + "/approve")
				.header("Authorization", "Bearer " + adminToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"remarks\":\"Approved\"}"))
			.andExpect(status().isOk());

		// Partner B registers & gets rejected then resubmits -> notifications delivered properly
		long orgBId = objectMapper.readTree(
			mockMvc.perform(post("/api/partners")
					.header("Authorization", "Bearer " + partnerBToken)
					.contentType(MediaType.APPLICATION_JSON)
					.content(objectMapper.writeValueAsString(Map.of(
						"name", "Beta Aid Org",
						"type", "NGO",
						"contactPerson", "Ravi",
						"contactNumber", "9876501234",
						"serviceArea", "South Ward"
					))))
				.andExpect(status().isCreated())
				.andReturn().getResponse().getContentAsString()
		).get("id").asLong();

		mockMvc.perform(patch("/api/admin/partners/" + orgBId + "/reject")
				.header("Authorization", "Bearer " + adminToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"reason\":\"Incomplete area details\"}"))
			.andExpect(status().isOk());
		mockMvc.perform(post("/api/partners/me/resubmit")
				.header("Authorization", "Bearer " + partnerBToken))
			.andExpect(status().isOk());

		// 3. Coordinator creates & verifies need; Partner A publishes offer; Coordinator allocates 100% -> OFFER_EXHAUSTED
		LocalDateTime now = LocalDateTime.now().withNano(0);
		long needId = objectMapper.readTree(
			mockMvc.perform(post("/api/coordinator/needs")
					.header("Authorization", "Bearer " + coordToken)
					.contentType(MediaType.APPLICATION_JSON)
					.content(objectMapper.writeValueAsString(Map.of(
						"category", "FOOD",
						"quantity", 50,
						"unit", "KG",
						"urgency", "HIGH",
						"area", "North Ward",
						"householdSizeBand", "3-5",
						"description", "Food ration",
						"validUntil", now.plusDays(4).format(ISO)
					))))
				.andExpect(status().isCreated())
				.andReturn().getResponse().getContentAsString()
		).get("id").asLong();

		mockMvc.perform(patch("/api/coordinator/needs/" + needId + "/verify")
				.header("Authorization", "Bearer " + coordToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"remarks\":\"Verified\"}"))
			.andExpect(status().isOk());

		long offerId = objectMapper.readTree(
			mockMvc.perform(post("/api/partner/offers")
					.header("Authorization", "Bearer " + partnerAToken)
					.contentType(MediaType.APPLICATION_JSON)
					.content(objectMapper.writeValueAsString(Map.of(
						"resourceName", "Rice Packs",
						"category", "FOOD",
						"quantity", 50,
						"unit", "KG",
						"area", "North Ward",
						"description", "Fortified rice",
						"availableFrom", now.minusHours(1).format(ISO),
						"availableUntil", now.plusDays(5).format(ISO)
					))))
				.andExpect(status().isCreated())
				.andReturn().getResponse().getContentAsString()
		).get("id").asLong();

		long allocId = objectMapper.readTree(
			mockMvc.perform(post("/api/coordinator/allocations")
					.header("Authorization", "Bearer " + coordToken)
					.contentType(MediaType.APPLICATION_JSON)
					.content(objectMapper.writeValueAsString(Map.of(
						"needId", needId,
						"offerId", offerId,
						"allocatedQty", 50,
						"requestId", "m11-alloc-1"
					))))
				.andExpect(status().isCreated())
				.andReturn().getResponse().getContentAsString()
		).get("id").asLong();

		// 4. Coordinator assigns dispatch to Volunteer A, reassigns to Volunteer B, Volunteer B accepts, picks up, delivers, verifies
		long dispatchId = objectMapper.readTree(
			mockMvc.perform(post("/api/coordinator/dispatch")
					.header("Authorization", "Bearer " + coordToken)
					.contentType(MediaType.APPLICATION_JSON)
					.content(objectMapper.writeValueAsString(Map.of(
						"allocationId", allocId,
						"volunteerId", volunteerA.getId(),
						"plannedPickupAt", now.plusHours(1).format(ISO),
						"plannedDeliveryAt", now.plusHours(4).format(ISO),
						"remarks", "Initial assignment"
					))))
				.andExpect(status().isCreated())
				.andReturn().getResponse().getContentAsString()
		).get("id").asLong();

		mockMvc.perform(patch("/api/coordinator/dispatch/" + dispatchId + "/reassign")
				.header("Authorization", "Bearer " + coordToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content(objectMapper.writeValueAsString(Map.of(
					"volunteerId", volunteerB.getId(),
					"reason", "Balancing workload"
				))))
			.andExpect(status().isOk());

		mockMvc.perform(patch("/api/volunteer/tasks/" + dispatchId + "/accept")
				.header("Authorization", "Bearer " + volBToken))
			.andExpect(status().isOk());
		mockMvc.perform(patch("/api/volunteer/tasks/" + dispatchId + "/pickup")
				.header("Authorization", "Bearer " + volBToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"remarks\":\"Loaded\"}"))
			.andExpect(status().isOk());
		mockMvc.perform(patch("/api/volunteer/tasks/" + dispatchId + "/deliver")
				.header("Authorization", "Bearer " + volBToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"deliveredQty\":50,\"remarks\":\"Delivered to ward\"}"))
			.andExpect(status().isOk());

		String ackCode = objectMapper.readTree(
			mockMvc.perform(post("/api/coordinator/dispatch/" + dispatchId + "/acknowledgement-code")
					.header("Authorization", "Bearer " + coordToken))
				.andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString()
		).get("acknowledgementCode").asText();

		mockMvc.perform(post("/api/volunteer/tasks/" + dispatchId + "/acknowledge")
				.header("Authorization", "Bearer " + volBToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content(objectMapper.writeValueAsString(Map.of("acknowledgementCode", ackCode))))
			.andExpect(status().isOk());

		// Assert notification types per role + recipient isolation!
		mockMvc.perform(get("/api/notifications")
				.header("Authorization", "Bearer " + partnerAToken)
				.param("size", "50"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.content[*].type", hasItem("PARTNER_VERIFIED")))
			.andExpect(jsonPath("$.content[*].type", hasItem("ALLOCATION_CREATED")))
			.andExpect(jsonPath("$.content[*].type", hasItem("OFFER_EXHAUSTED")))
			.andExpect(jsonPath("$.content[*].type", hasItem("RESOURCE_PICKED_UP")))
			.andExpect(jsonPath("$.content[*].type", hasItem("DELIVERY_REPORTED")))
			.andExpect(jsonPath("$.content[*].type", hasItem("DELIVERY_VERIFIED")))
			.andExpect(jsonPath("$.content[*].type", not(hasItem("PARTNER_REJECTED"))));

		// Partner B received only its own rejection notification — NOT Partner A's allocations/deliveries
		MvcResult partnerBNotifsRes = mockMvc.perform(get("/api/notifications")
				.header("Authorization", "Bearer " + partnerBToken))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.totalElements").value(1))
			.andExpect(jsonPath("$.content[0].type").value("PARTNER_REJECTED"))
			.andReturn();
		long partnerBNotifId = objectMapper.readTree(partnerBNotifsRes.getResponse().getContentAsString())
			.get("content").get(0).get("id").asLong();

		// Volunteer A received TASK_ASSIGNED then TASK_REASSIGNED (and NOT DELIVERY_VERIFIED for Volunteer B)
		mockMvc.perform(get("/api/notifications")
				.header("Authorization", "Bearer " + volAToken))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.content[*].type", hasItem("TASK_ASSIGNED")))
			.andExpect(jsonPath("$.content[*].type", hasItem("TASK_REASSIGNED")))
			.andExpect(jsonPath("$.content[*].type", not(hasItem("DELIVERY_VERIFIED"))));

		// Volunteer B received TASK_ASSIGNED and DELIVERY_VERIFIED
		mockMvc.perform(get("/api/notifications")
				.header("Authorization", "Bearer " + volBToken))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.content[*].type", hasItem("TASK_ASSIGNED")))
			.andExpect(jsonPath("$.content[*].type", hasItem("DELIVERY_VERIFIED")));

		// Admin received PARTNER_REGISTERED and PARTNER_RESUBMITTED; Coordinator did NOT receive admin partner review notifications
		mockMvc.perform(get("/api/notifications")
				.header("Authorization", "Bearer " + adminToken)
				.param("size", "50"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.content[*].type", hasItem("PARTNER_REGISTERED")))
			.andExpect(jsonPath("$.content[*].type", hasItem("PARTNER_RESUBMITTED")));

		// Coordinator received NEED_CREATED, NEED_VERIFIED, OFFER_PUBLISHED, TASK_ACCEPTED, DELIVERY_AWAITING_VERIFICATION, NEED_FULFILLED, DELIVERY_VERIFIED
		mockMvc.perform(get("/api/notifications")
				.header("Authorization", "Bearer " + coordToken)
				.param("size", "50"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.content[*].type", not(hasItem("PARTNER_REGISTERED"))))
			.andExpect(jsonPath("$.content[*].type", hasItem("NEED_CREATED")))
			.andExpect(jsonPath("$.content[*].type", hasItem("NEED_VERIFIED")))
			.andExpect(jsonPath("$.content[*].type", hasItem("OFFER_PUBLISHED")))
			.andExpect(jsonPath("$.content[*].type", hasItem("TASK_ACCEPTED")))
			.andExpect(jsonPath("$.content[*].type", hasItem("DELIVERY_AWAITING_VERIFICATION")))
			.andExpect(jsonPath("$.content[*].type", hasItem("NEED_FULFILLED")))
			.andExpect(jsonPath("$.content[*].type", hasItem("DELIVERY_VERIFIED")));

		// Unauthenticated -> 401; cross-user read / mark-read -> 403; nonexistent -> 404
		mockMvc.perform(get("/api/notifications")).andExpect(status().isUnauthorized());
		mockMvc.perform(get("/api/notifications/" + partnerBNotifId)
				.header("Authorization", "Bearer " + partnerAToken))
			.andExpect(status().isForbidden());
		mockMvc.perform(patch("/api/notifications/" + partnerBNotifId + "/read")
				.header("Authorization", "Bearer " + partnerAToken))
			.andExpect(status().isForbidden());
		mockMvc.perform(get("/api/notifications/999999")
				.header("Authorization", "Bearer " + partnerAToken))
			.andExpect(status().isNotFound());

		// Summary, mark single read, filter unread/read, mark-all read (does not alter other users!)
		mockMvc.perform(get("/api/notifications/summary")
				.header("Authorization", "Bearer " + partnerBToken))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.unreadCount").value(1))
			.andExpect(jsonPath("$.totalCount").value(1));

		mockMvc.perform(patch("/api/notifications/" + partnerBNotifId + "/read")
				.header("Authorization", "Bearer " + partnerBToken))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.read").value(true))
			.andExpect(jsonPath("$.readAt").isNotEmpty())
			.andExpect(jsonPath("$.unreadCount").value(0));

		long partnerAUnreadBeforeAll = notificationRepo.countByRecipientIdAndIsReadFalse(partnerUserA.getId());
		assertThat(partnerAUnreadBeforeAll).isGreaterThan(0);

		mockMvc.perform(patch("/api/notifications/read-all")
				.header("Authorization", "Bearer " + partnerAToken))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.unreadCount").value(0));

		mockMvc.perform(get("/api/notifications")
				.header("Authorization", "Bearer " + partnerAToken)
				.param("read", "UNREAD"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.totalElements").value(0));

		assertThat(notificationRepo.countByRecipientIdAndIsReadFalse(coordinator.getId())).isGreaterThan(0);
	}

	@Test
	void schedulerGeneratesAllSixRemindersPreventsDuplicatesRespectsReassignmentAndCooldown() throws Exception {
		LocalDateTime baseNow = LocalDateTime.of(2026, 12, 20, 10, 0);
		PartnerOrganization orgA = savePartnerOrg(partnerUserA, "Sched Partner A", VerificationStatus.VERIFIED);

		// 1. Need expiring within 24h + 2. Offer expiring within 24h
		AidNeed expiringNeed = saveNeed("WATER", "100.00", "LITRE", UrgencyLevel.HIGH, "Ward 1", baseNow.plusHours(6), NeedStatus.OPEN);
		ResourceOffer expiringOffer = saveOffer(orgA, "Water Tanker", "WATER", "100.00", "LITRE", "Central", baseNow.minusDays(1), baseNow.plusHours(8), OfferStatus.AVAILABLE);

		// 3. Pickup upcoming (within 2h) & Delivery upcoming (within 2h)
		Allocation allocUpcoming = saveAllocation(expiringNeed, expiringOffer, "20.00", AllocationStatus.DISPATCHED);
		DispatchTask upcomingTask = saveDispatch(allocUpcoming, volunteerA, DispatchStatus.ACCEPTED, baseNow.plusMinutes(45), baseNow.plusMinutes(90));

		// 4. Overdue task currently assigned to Volunteer A (then reassigned to Volunteer B!)
		AidNeed overdueNeed = saveNeed("FOOD", "30.00", "KG", UrgencyLevel.CRITICAL, "Ward 2", baseNow.plusDays(3), NeedStatus.OPEN);
		ResourceOffer overdueOffer = saveOffer(orgA, "Dry Grains", "FOOD", "30.00", "KG", "Central", baseNow.minusDays(1), baseNow.plusDays(5), OfferStatus.AVAILABLE);
		Allocation allocOverdue = saveAllocation(overdueNeed, overdueOffer, "15.00", AllocationStatus.DISPATCHED);
		DispatchTask overdueTask = saveDispatch(allocOverdue, volunteerA, DispatchStatus.ACCEPTED, baseNow.minusHours(5), baseNow.minusHours(1));

		// 5. Delivered task awaiting verification > 24h
		Allocation allocVerif = saveAllocation(overdueNeed, overdueOffer, "15.00", AllocationStatus.DISPATCHED);
		DispatchTask unverifiedTask = saveDispatch(allocVerif, volunteerB, DispatchStatus.DELIVERED, baseNow.minusHours(30), baseNow.minusHours(25));
		unverifiedTask.setPickedUpAt(baseNow.minusHours(29));
		unverifiedTask.setDeliveredAt(baseNow.minusHours(26));
		unverifiedTask.setReportedDeliveredQty(new BigDecimal("15.00"));
		dispatchTaskRepo.saveAndFlush(unverifiedTask);

		int firstRunCount = notificationScheduler.processScheduledNotifications(baseNow);
		assertThat(firstRunCount).isGreaterThanOrEqualTo(6);

		// Verify all 6 scheduler notification types persisted with right recipients & severities
		List<Notification> coordNotifs = notificationRepo.findAll().stream()
			.filter(n -> n.getRecipient().getId().equals(coordinator.getId()))
			.toList();
		assertThat(coordNotifs).extracting(Notification::getType)
			.contains(NotificationType.NEED_EXPIRING, NotificationType.TASK_OVERDUE, NotificationType.VERIFICATION_OVERDUE);
		assertThat(coordNotifs.stream().filter(n -> n.getType() == NotificationType.TASK_OVERDUE))
			.allMatch(n -> n.getSeverity() == NotificationSeverity.CRITICAL);

		assertThat(notificationRepo.findAll().stream()
			.filter(n -> n.getRecipient().getId().equals(partnerUserA.getId()))
			.map(Notification::getType))
			.contains(NotificationType.OFFER_EXPIRING);

		assertThat(notificationRepo.findAll().stream()
			.filter(n -> n.getRecipient().getId().equals(volunteerA.getId()))
			.map(Notification::getType))
			.contains(NotificationType.PICKUP_REMINDER, NotificationType.DELIVERY_REMINDER, NotificationType.TASK_OVERDUE);

		// Running again 10 minutes later MUST NOT create duplicates!
		int repeatRunCount = notificationScheduler.processScheduledNotifications(baseNow.plusMinutes(10));
		assertThat(repeatRunCount).isZero();

		// Reassign overdue task from Volunteer A to Volunteer B, advance beyond 24h cooldown:
		// ONLY Volunteer B (and coordinator) receives new cooldown overdue reminder — NOT Volunteer A!
		overdueTask.setVolunteer(volunteerB);
		dispatchTaskRepo.saveAndFlush(overdueTask);
		long volAOverdueBefore = notificationRepo.findAll().stream()
			.filter(n -> n.getRecipient().getId().equals(volunteerA.getId())
				&& n.getType() == NotificationType.TASK_OVERDUE
				&& overdueTask.getId().equals(n.getEntityId()))
			.count();
		long volBOverdueBefore = notificationRepo.findAll().stream()
			.filter(n -> n.getRecipient().getId().equals(volunteerB.getId())
				&& n.getType() == NotificationType.TASK_OVERDUE
				&& overdueTask.getId().equals(n.getEntityId()))
			.count();

		notificationScheduler.processScheduledNotifications(baseNow.plusHours(25));

		long volAOverdueAfter = notificationRepo.findAll().stream()
			.filter(n -> n.getRecipient().getId().equals(volunteerA.getId())
				&& n.getType() == NotificationType.TASK_OVERDUE
				&& overdueTask.getId().equals(n.getEntityId()))
			.count();
		long volBOverdueAfter = notificationRepo.findAll().stream()
			.filter(n -> n.getRecipient().getId().equals(volunteerB.getId())
				&& n.getType() == NotificationType.TASK_OVERDUE
				&& overdueTask.getId().equals(n.getEntityId()))
			.count();
		assertThat(volAOverdueAfter).isEqualTo(volAOverdueBefore);
		assertThat(volBOverdueAfter).isEqualTo(volBOverdueBefore + 1);

		// Concurrent duplicate reminder check against DB unique constraint uk_notif_recipient_event_key
		ExecutorService pool = Executors.newFixedThreadPool(4);
		CountDownLatch gate = new CountDownLatch(1);
		Callable<Boolean> task = () -> {
			gate.await();
			return notificationService.tryCreateReminderNotification(
				coordinator,
				NotificationType.NEED_EXPIRING,
				NotificationSeverity.WARNING,
				"Concurrent reminder",
				"Single insert expected",
				"AidNeed",
				expiringNeed.getId(),
				"CONCURRENT_REMINDER_KEY_TEST"
			);
		};
		List<Future<Boolean>> futures = List.of(pool.submit(task), pool.submit(task), pool.submit(task), pool.submit(task));
		gate.countDown();
		long inserted = 0;
		for (Future<Boolean> f : futures) {
			if (f.get()) {
				inserted++;
			}
		}
		pool.shutdown();
		assertThat(inserted).isEqualTo(1L);

		// Automated system expiry services generate SYSTEM audit events + NEED_EXPIRED / OFFER_EXPIRED notifications
		expiringNeed.setValidUntil(LocalDateTime.now().minusMinutes(5));
		aidNeedRepo.saveAndFlush(expiringNeed);
		expiringOffer.setAvailableUntil(LocalDateTime.now().minusMinutes(5));
		resourceOfferRepo.saveAndFlush(expiringOffer);

		assertThat(needExpiryService.expireOverdueNeeds()).isGreaterThanOrEqualTo(1);
		assertThat(resourceOfferExpiryService.expireOverdueOffers()).isGreaterThanOrEqualTo(1);

		assertThat(auditEventRepo.findByEntityTypeAndEntityIdOrderByCreatedAtDescIdDesc("AidNeed", expiringNeed.getId()))
			.anySatisfy(event -> {
				assertThat(event.getAction()).isEqualTo("NEED_EXPIRED");
				assertThat(event.getSource()).isEqualTo("SYSTEM");
				assertThat(event.getActorRoleAtEvent()).isEqualTo("SYSTEM");
			});
	}

	@Test
	void coordinatorAuditFilteringSortingImmutabilityAndSecureCsvExportWork() throws Exception {
		PartnerOrganization orgA = savePartnerOrg(partnerUserA, "=SUM(1,1) Relief Org", VerificationStatus.VERIFIED);
		AidNeed need = saveNeed("HYGIENE", "10.00", "KIT", UrgencyLevel.MEDIUM, "East Sector", LocalDateTime.now().plusDays(2), NeedStatus.OPEN);

		auditService.recordEvent(
			coordinator,
			"AidNeed",
			need.getId(),
			"NEED_VERIFIED",
			"Verified need with formula check =cmd|'/C calc'!A0"
		);
		auditService.recordEvent(
			partnerUserA,
			"PartnerOrganization",
			orgA.getId(),
			"PARTNER_REGISTERED",
			"Registered partner +123 formula test"
		);
		auditService.recordEvent(
			null,
			"AidNeed",
			need.getId(),
			"NEED_EXPIRED",
			"SYSTEM_AUTO_EXPIRY: Expired automatically"
		);

		// Role enforcement: Coordinator/Partner/Volunteer 403, Unauthenticated 401
		mockMvc.perform(get("/api/admin/audit")).andExpect(status().isUnauthorized());
		mockMvc.perform(get("/api/admin/audit").header("Authorization", "Bearer " + coordToken))
			.andExpect(status().isForbidden());
		mockMvc.perform(get("/api/admin/audit").header("Authorization", "Bearer " + partnerAToken))
			.andExpect(status().isForbidden());
		mockMvc.perform(get("/api/admin/audit").header("Authorization", "Bearer " + volAToken))
			.andExpect(status().isForbidden());
		mockMvc.perform(get("/api/admin/audit/export").header("Authorization", "Bearer " + coordToken))
			.andExpect(status().isForbidden());
		mockMvc.perform(get("/api/admin/audit/export").header("Authorization", "Bearer " + partnerAToken))
			.andExpect(status().isForbidden());

		// Immutability: no edit or delete endpoints exist on /api/admin/audit/**
		mockMvc.perform(delete("/api/admin/audit/1").header("Authorization", "Bearer " + adminToken))
			.andExpect(status().isMethodNotAllowed());
		mockMvc.perform(put("/api/admin/audit/1").header("Authorization", "Bearer " + adminToken))
			.andExpect(status().isMethodNotAllowed());

		// Filter by source=SYSTEM, actorRole=PARTNER, search, pagination, invalid sort rejection
		mockMvc.perform(get("/api/admin/audit")
				.header("Authorization", "Bearer " + adminToken)
				.param("source", "SYSTEM"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.totalElements").value(1))
			.andExpect(jsonPath("$.content[0].action").value("NEED_EXPIRED"))
			.andExpect(jsonPath("$.content[0].actorName").value("System Scheduler"))
			.andExpect(jsonPath("$.content[0].source").value("SYSTEM"));

		mockMvc.perform(get("/api/admin/audit")
				.header("Authorization", "Bearer " + adminToken)
				.param("actorRole", "PARTNER")
				.param("action", "PARTNER_REGISTERED"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.totalElements").value(1))
			.andExpect(jsonPath("$.content[0].actorId").value(partnerUserA.getId()));

		mockMvc.perform(get("/api/admin/audit")
				.header("Authorization", "Bearer " + adminToken)
				.param("sort", "actorEmail,desc"))
			.andExpect(status().isBadRequest());

		// Single audit details
		AuditEvent sampleEvent = auditEventRepo.findAll().get(0);
		mockMvc.perform(get("/api/admin/audit/" + sampleEvent.getId())
				.header("Authorization", "Bearer " + adminToken))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.id").value(sampleEvent.getId()));

		// CSV export: security headers, formula neutralization, excluded secrets, non-recursive AUDIT_EXPORTED log
		MvcResult csvRes = mockMvc.perform(get("/api/admin/audit/export")
				.header("Authorization", "Bearer " + adminToken)
				.param("entityType", "AidNeed"))
			.andExpect(status().isOk())
			.andExpect(content().contentTypeCompatibleWith("text/csv"))
			.andExpect(header().string("X-Content-Type-Options", "nosniff"))
			.andExpect(header().string("Cache-Control", "no-store"))
			.andReturn();

		String csvBody = new String(csvRes.getResponse().getContentAsByteArray(), StandardCharsets.UTF_8);
		assertThat(csvBody).contains("NEED_VERIFIED", "NEED_EXPIRED");
		assertThat(csvBody).doesNotContain("passwordHash", "acknowledgementCodeHash", "Bearer");
		assertThat(auditEventRepo.findAll().stream().filter(e -> "AUDIT_EXPORTED".equals(e.getAction())).count())
			.isEqualTo(1L);

		// Verify formula prefixing when cell itself starts with '='
		auditService.recordEvent(adminUser, "AidNeed", need.getId(), "FORMULA_TEST", "=1+2");
		String formulaCsv = new String(
			mockMvc.perform(get("/api/admin/audit/export")
					.header("Authorization", "Bearer " + adminToken)
					.param("action", "FORMULA_TEST"))
				.andExpect(status().isOk())
				.andReturn().getResponse().getContentAsByteArray(),
			StandardCharsets.UTF_8
		);
		assertThat(formulaCsv).contains("\"'=1+2\"");

		// Exceeding max export row limit returns HTTP 413 Payload Too Large
		Object auditTarget = AopTestUtils.getUltimateTargetObject(auditService);
		Object originalMax = ReflectionTestUtils.getField(auditTarget, "maxExportRows");
		try {
			ReflectionTestUtils.setField(auditTarget, "maxExportRows", 1);
			mockMvc.perform(get("/api/admin/audit/export")
					.header("Authorization", "Bearer " + adminToken))
				.andExpect(status().isPayloadTooLarge());
		} finally {
			ReflectionTestUtils.setField(auditTarget, "maxExportRows", originalMax);
		}
	}

	private User createUser(String name, String email, String rawPassword, Role role) {
		User user = new User();
		user.setName(name);
		user.setEmail(email);
		user.setPasswordHash(passwordEncoder.encode(rawPassword));
		user.setRole(role);
		if (role == Role.COORDINATOR) {
			user.setAssignedAreaList(List.of("North Ward", "Ward 1", "Ward 2", "East Sector"));
		}
		return userRepo.saveAndFlush(user);
	}

	private String login(String email, String password) throws Exception {
		MvcResult res = mockMvc.perform(post("/api/auth/login")
				.contentType(MediaType.APPLICATION_JSON)
				.content(objectMapper.writeValueAsString(Map.of("email", email, "password", password))))
			.andExpect(status().isOk())
			.andReturn();
		JsonNode root = objectMapper.readTree(res.getResponse().getContentAsString());
		return root.get("token").asText();
	}

	private PartnerOrganization savePartnerOrg(User owner, String name, VerificationStatus status) {
		PartnerOrganization org = new PartnerOrganization();
		org.setUser(owner);
		org.setName(name);
		org.setType("NGO");
		org.setContactPerson(owner.getName());
		org.setContactNumber("9876543210");
		org.setServiceArea("Central Hub");
		org.setVerificationStatus(status);
		return partnerRepo.saveAndFlush(org);
	}

	private AidNeed saveNeed(
			String category,
			String qty,
			String unit,
			UrgencyLevel urgency,
			String area,
			LocalDateTime validUntil,
			NeedStatus status) {
		AidNeed need = new AidNeed();
		need.setCreatedBy(coordinator);
		need.setCategory(category);
		need.setQuantity(new BigDecimal(qty));
		need.setUnit(unit);
		need.setUrgency(urgency);
		need.setArea(area);
		need.setHouseholdSizeBand("3-5");
		need.setDescription("Need description");
		need.setValidUntil(validUntil);
		need.setStatus(status);
		need.setVerifiedBy(coordinator);
		need.setVerifiedAt(LocalDateTime.now().minusHours(2));
		return aidNeedRepo.saveAndFlush(need);
	}

	private ResourceOffer saveOffer(
			PartnerOrganization partner,
			String name,
			String category,
			String qty,
			String unit,
			String area,
			LocalDateTime from,
			LocalDateTime until,
			OfferStatus status) {
		ResourceOffer offer = new ResourceOffer();
		offer.setPartner(partner);
		offer.setResourceName(name);
		offer.setCategory(category);
		offer.setQuantity(new BigDecimal(qty));
		offer.setUnit(unit);
		offer.setArea(area);
		offer.setDescription("Offer description");
		offer.setAvailableFrom(from);
		offer.setAvailableUntil(until);
		offer.setStatus(status);
		return resourceOfferRepo.saveAndFlush(offer);
	}

	private Allocation saveAllocation(AidNeed need, ResourceOffer offer, String qty, AllocationStatus status) {
		Allocation alloc = new Allocation();
		alloc.setNeed(need);
		alloc.setOffer(offer);
		alloc.setAllocatedQty(new BigDecimal(qty));
		alloc.setCreatedBy(coordinator);
		alloc.setStatus(status);
		return allocationRepo.saveAndFlush(alloc);
	}

	private DispatchTask saveDispatch(
			Allocation alloc,
			User vol,
			DispatchStatus status,
			LocalDateTime pickup,
			LocalDateTime delivery) {
		DispatchTask task = new DispatchTask();
		task.setAllocation(alloc);
		task.setVolunteer(vol);
		task.setAssignedBy(coordinator);
		task.setAssignedAt(LocalDateTime.now().minusHours(4));
		task.setPlannedPickupAt(pickup);
		task.setPlannedDeliveryAt(delivery);
		task.setPlannedAt(delivery);
		task.setStatus(status);
		if (status != DispatchStatus.ASSIGNED) {
			task.setAcceptedAt(LocalDateTime.now().minusHours(3));
		}
		return dispatchTaskRepo.saveAndFlush(task);
	}
}
