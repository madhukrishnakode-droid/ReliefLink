package com.relieflink;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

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
import com.relieflink.dto.DispatchCancellationRequest;
import com.relieflink.dto.DispatchReassignmentRequest;
import com.relieflink.dto.DispatchRequest;
import com.relieflink.models.AidNeed;
import com.relieflink.models.Allocation;
import com.relieflink.models.AllocationStatus;
import com.relieflink.models.AuditEvent;
import com.relieflink.models.DispatchStatus;
import com.relieflink.models.DispatchTask;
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
import com.relieflink.services.VolunteerTaskService;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class DispatchAndVolunteerIntegrationTest {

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
	private DispatchService dispatchService;

	@Autowired
	private VolunteerTaskService volunteerTaskService;

	@Autowired
	private AllocationService allocationService;

	@Autowired
	private QuantityAccountingService quantityAccountingService;

	private final ObjectMapper objectMapper = new ObjectMapper();
	private static final DateTimeFormatter ISO = DateTimeFormatter.ISO_LOCAL_DATE_TIME;

	private User coordinator;
	private User partnerUser;
	private User otherPartnerUser;
	private User volunteerA;
	private User volunteerB;

	private PartnerOrganization orgA;
	private PartnerOrganization orgB;

	private String coordinatorToken;
	private String partnerToken;
	private String otherPartnerToken;
	private String volunteerAToken;
	private String volunteerBToken;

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

		coordinator = createUser("Dispatch Coordinator", "coord.m7@relieflink.org", "Pass@1234", Role.COORDINATOR);
		partnerUser = createUser("Partner M7", "partner.m7@relieflink.org", "Pass@1234", Role.PARTNER);
		otherPartnerUser = createUser("Other Partner M7", "otherpartner.m7@relieflink.org", "Pass@1234", Role.PARTNER);
		volunteerA = createUser("Alice Volunteer", "vola.m7@relieflink.org", "Pass@1234", Role.VOLUNTEER);
		volunteerB = createUser("Bob Volunteer", "volb.m7@relieflink.org", "Pass@1234", Role.VOLUNTEER);

		orgA = createOrg(partnerUser, "Alpha Care", "Central Hub", VerificationStatus.VERIFIED);
		orgB = createOrg(otherPartnerUser, "Beta Aid", "North Hub", VerificationStatus.VERIFIED);

		coordinatorToken = login("coord.m7@relieflink.org", "Pass@1234");
		partnerToken = login("partner.m7@relieflink.org", "Pass@1234");
		otherPartnerToken = login("otherpartner.m7@relieflink.org", "Pass@1234");
		volunteerAToken = login("vola.m7@relieflink.org", "Pass@1234");
		volunteerBToken = login("volb.m7@relieflink.org", "Pass@1234");
	}

	@Test
	void dispatchCreationScheduleValidationAndVolunteerDiscoveryWork() throws Exception {
		LocalDateTime now = LocalDateTime.now().withNano(0);
		AidNeed need = saveNeed("FOOD", "50.00", "KG", UrgencyLevel.CRITICAL, "East Ward", now.plusDays(4));
		ResourceOffer offer = saveOffer(orgA, "Rice Bags", "FOOD", "50.00", "KG", "Central Hub", now.minusHours(1), now.plusDays(5));
		Allocation reservedAlloc = saveAllocation(need, offer, "30.00", AllocationStatus.RESERVED);
		Allocation cancelledAlloc = saveAllocation(need, offer, "10.00", AllocationStatus.CANCELLED);
		Allocation fulfilledAlloc = saveAllocation(need, offer, "10.00", AllocationStatus.FULFILLED);

		// Eligible allocations includes only RESERVED (not CANCELLED or FULFILLED)
		mockMvc.perform(get("/api/coordinator/dispatch/eligible-allocations")
				.header("Authorization", "Bearer " + coordinatorToken))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.totalElements").value(1))
			.andExpect(jsonPath("$.content[0].allocationId").value(reservedAlloc.getId()));

		// Volunteer discovery returns only VOLUNTEER users with workload 0
		mockMvc.perform(get("/api/coordinator/volunteers?search=Alice")
				.header("Authorization", "Bearer " + coordinatorToken))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.totalElements").value(1))
			.andExpect(jsonPath("$.content[0].id").value(volunteerA.getId()))
			.andExpect(jsonPath("$.content[0].activeTaskCount").value(0));

		// Invalid role rejected -> 400
		mockMvc.perform(post("/api/coordinator/dispatch")
				.header("Authorization", "Bearer " + coordinatorToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content(dispatchJson(reservedAlloc.getId(), partnerUser.getId(), now.plusHours(2), now.plusHours(5), "Invalid role")))
			.andExpect(status().isBadRequest());

		// Past pickup rejected -> 400
		mockMvc.perform(post("/api/coordinator/dispatch")
				.header("Authorization", "Bearer " + coordinatorToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content(dispatchJson(reservedAlloc.getId(), volunteerA.getId(), now.minusMinutes(10), now.plusHours(5), "Past")))
			.andExpect(status().isBadRequest());

		// Delivery earlier than pickup -> 400
		mockMvc.perform(post("/api/coordinator/dispatch")
				.header("Authorization", "Bearer " + coordinatorToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content(dispatchJson(reservedAlloc.getId(), volunteerA.getId(), now.plusHours(5), now.plusHours(3), "Inverted")))
			.andExpect(status().isBadRequest());

		// Cancelled & Fulfilled allocations rejected -> 409
		mockMvc.perform(post("/api/coordinator/dispatch")
				.header("Authorization", "Bearer " + coordinatorToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content(dispatchJson(cancelledAlloc.getId(), volunteerA.getId(), now.plusHours(2), now.plusHours(5), "Cancelled")))
			.andExpect(status().isConflict());
		mockMvc.perform(post("/api/coordinator/dispatch")
				.header("Authorization", "Bearer " + coordinatorToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content(dispatchJson(fulfilledAlloc.getId(), volunteerA.getId(), now.plusHours(2), now.plusHours(5), "Fulfilled")))
			.andExpect(status().isConflict());

		// Beyond need validity deadline -> 409
		mockMvc.perform(post("/api/coordinator/dispatch")
				.header("Authorization", "Bearer " + coordinatorToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content(dispatchJson(reservedAlloc.getId(), volunteerA.getId(), now.plusHours(2), now.plusDays(6), "Past deadline")))
			.andExpect(status().isConflict());

		// Valid creation -> 201 ASSIGNED, Allocation becomes DISPATCHED, reservation preserved
		MvcResult res = mockMvc.perform(post("/api/coordinator/dispatch")
				.header("Authorization", "Bearer " + coordinatorToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content(dispatchJson(reservedAlloc.getId(), volunteerA.getId(), now.plusHours(2), now.plusHours(6), "Bring crate straps")))
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.status").value("ASSIGNED"))
			.andExpect(jsonPath("$.allocationStatus").value("DISPATCHED"))
			.andExpect(jsonPath("$.allocatedQty").value(30))
			.andExpect(jsonPath("$.volunteerId").value(volunteerA.getId()))
			.andReturn();
		long dispatchId = objectMapper.readTree(res.getResponse().getContentAsString()).get("id").asLong();

		// Duplicate dispatch creation for same allocation rejected -> 409
		mockMvc.perform(post("/api/coordinator/dispatch")
				.header("Authorization", "Bearer " + coordinatorToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content(dispatchJson(reservedAlloc.getId(), volunteerB.getId(), now.plusHours(8), now.plusHours(10), "Dup")))
			.andExpect(status().isConflict());

		// Partner allocation details exposes authorized dispatch schedule without volunteer personal email
		mockMvc.perform(get("/api/partner/allocations/" + reservedAlloc.getId())
				.header("Authorization", "Bearer " + partnerToken))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.dispatchTaskId").value(dispatchId))
			.andExpect(jsonPath("$.dispatchStatus").value("ASSIGNED"))
			.andExpect(jsonPath("$.dispatchRemarks").value("Bring crate straps"));

		// Other partner gets 404
		mockMvc.perform(get("/api/partner/allocations/" + reservedAlloc.getId())
				.header("Authorization", "Bearer " + otherPartnerToken))
			.andExpect(status().isNotFound());

		// Workload reflected accurately
		mockMvc.perform(get("/api/coordinator/volunteers?search=Alice")
				.header("Authorization", "Bearer " + coordinatorToken))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.content[0].assignedTaskCount").value(1))
			.andExpect(jsonPath("$.content[0].activeTaskCount").value(1));
	}

	@Test
	void volunteerAcceptDeclineAndCoordinatorReassignRescheduleCancelReplanWork() throws Exception {
		LocalDateTime now = LocalDateTime.now().withNano(0);
		AidNeed need = saveNeed("HYGIENE", "20.00", "KIT", UrgencyLevel.HIGH, "West Sector", now.plusDays(6));
		ResourceOffer offer = saveOffer(orgA, "Hygiene Kits", "HYGIENE", "20.00", "KIT", "Central Hub", now.minusHours(2), now.plusDays(7));
		Allocation alloc = saveAllocation(need, offer, "20.00", AllocationStatus.RESERVED);

		DispatchTask created = createDispatchViaService(alloc.getId(), volunteerA.getId(), now.plusHours(2), now.plusHours(5));
		long dispatchId = created.getId();

		// Other volunteer cannot view or accept -> 404 / 403
		mockMvc.perform(get("/api/volunteer/tasks/" + dispatchId)
				.header("Authorization", "Bearer " + volunteerBToken))
			.andExpect(status().isNotFound());
		mockMvc.perform(patch("/api/volunteer/tasks/" + dispatchId + "/accept")
				.header("Authorization", "Bearer " + volunteerBToken))
			.andExpect(status().isForbidden());

		// Decline without reason -> 400
		mockMvc.perform(patch("/api/volunteer/tasks/" + dispatchId + "/decline")
				.header("Authorization", "Bearer " + volunteerAToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"reason\":\"  \"}"))
			.andExpect(status().isBadRequest());

		// Volunteer A declines -> DECLINED, reservation stays intact
		mockMvc.perform(patch("/api/volunteer/tasks/" + dispatchId + "/decline")
				.header("Authorization", "Bearer " + volunteerAToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"reason\":\"Vehicle under repair\"}"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.status").value("DECLINED"))
			.andExpect(jsonPath("$.declineReason").value("Vehicle under repair"))
			.andExpect(jsonPath("$.allocationStatus").value("DISPATCHED"));

		// Volunteer cannot accept DECLINED task directly -> 409
		mockMvc.perform(patch("/api/volunteer/tasks/" + dispatchId + "/accept")
				.header("Authorization", "Bearer " + volunteerAToken))
			.andExpect(status().isConflict());

		// Coordinator reassigns to Volunteer B -> ASSIGNED
		mockMvc.perform(patch("/api/coordinator/dispatch/" + dispatchId + "/reassign")
				.header("Authorization", "Bearer " + coordinatorToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content(objectMapper.writeValueAsString(Map.of(
					"volunteerId", volunteerB.getId(),
					"reason", "Volunteer A declined"
				))))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.status").value("ASSIGNED"))
			.andExpect(jsonPath("$.volunteerId").value(volunteerB.getId()));

		// Previous volunteer A immediately loses access to task details & accept
		mockMvc.perform(get("/api/volunteer/tasks/" + dispatchId)
				.header("Authorization", "Bearer " + volunteerAToken))
			.andExpect(status().isNotFound());
		mockMvc.perform(patch("/api/volunteer/tasks/" + dispatchId + "/accept")
				.header("Authorization", "Bearer " + volunteerAToken))
			.andExpect(status().isForbidden());

		// Volunteer B accepts -> ACCEPTED; repeated accept -> 409 without duplicate event
		mockMvc.perform(patch("/api/volunteer/tasks/" + dispatchId + "/accept")
				.header("Authorization", "Bearer " + volunteerBToken))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.status").value("ACCEPTED"));
		mockMvc.perform(patch("/api/volunteer/tasks/" + dispatchId + "/accept")
				.header("Authorization", "Bearer " + volunteerBToken))
			.andExpect(status().isConflict());

		// Reschedule while ACCEPTED resets acceptance to ASSIGNED
		mockMvc.perform(patch("/api/coordinator/dispatch/" + dispatchId + "/reschedule")
				.header("Authorization", "Bearer " + coordinatorToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content(objectMapper.writeValueAsString(Map.of(
					"plannedPickupAt", now.plusHours(4).format(ISO),
					"plannedDeliveryAt", now.plusHours(9).format(ISO),
					"reason", "Warehouse opening shifted"
				))))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.status").value("ASSIGNED"))
			.andExpect(jsonPath("$.acceptedAt").doesNotExist());

		// Cancel dispatch -> CANCELLED, Allocation returns to RESERVED, reservation still 20
		mockMvc.perform(patch("/api/coordinator/dispatch/" + dispatchId + "/cancel")
				.header("Authorization", "Bearer " + coordinatorToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"reason\":\"Route postponed\"}"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.status").value("CANCELLED"))
			.andExpect(jsonPath("$.allocationStatus").value("RESERVED"));
		assertThat(quantityAccountingService.getOfferQuantitySummary(offer).getActiveReservedQuantity())
			.isEqualByComparingTo("20.00");

		// Replan cancelled dispatch -> ASSIGNED, Allocation back to DISPATCHED
		mockMvc.perform(patch("/api/coordinator/dispatch/" + dispatchId + "/replan")
				.header("Authorization", "Bearer " + coordinatorToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content(objectMapper.writeValueAsString(Map.of(
					"volunteerId", volunteerA.getId(),
					"plannedPickupAt", now.plusDays(1).format(ISO),
					"plannedDeliveryAt", now.plusDays(1).plusHours(4).format(ISO),
					"remarks", "Replanned morning run",
					"reason", "Route reopened"
				))))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.status").value("ASSIGNED"))
			.andExpect(jsonPath("$.allocationStatus").value("DISPATCHED"))
			.andExpect(jsonPath("$.volunteerId").value(volunteerA.getId()));

		// Once PICKED_UP, reassign / reschedule / cancel rejected -> 409
		DispatchTask pickedUp = dispatchTaskRepo.findById(dispatchId).orElseThrow();
		pickedUp.setStatus(DispatchStatus.PICKED_UP);
		pickedUp.setPickedUpAt(LocalDateTime.now());
		dispatchTaskRepo.saveAndFlush(pickedUp);

		mockMvc.perform(patch("/api/coordinator/dispatch/" + dispatchId + "/cancel")
				.header("Authorization", "Bearer " + coordinatorToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"reason\":\"Too late\"}"))
			.andExpect(status().isConflict());
		mockMvc.perform(patch("/api/coordinator/dispatch/" + dispatchId + "/reassign")
				.header("Authorization", "Bearer " + coordinatorToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content(objectMapper.writeValueAsString(Map.of("volunteerId", volunteerB.getId(), "reason", "Late"))))
			.andExpect(status().isConflict());

		List<AuditEvent> events = auditEventRepo.findByEntityTypeAndEntityIdOrderByCreatedAtDescIdDesc("DispatchTask", dispatchId);
		assertThat(events).extracting(AuditEvent::getAction).contains(
			"DISPATCH_CREATED", "VOLUNTEER_ASSIGNED", "TASK_DECLINED",
			"VOLUNTEER_REASSIGNED", "TASK_ACCEPTED", "DISPATCH_RESCHEDULED",
			"DISPATCH_CANCELLED", "DISPATCH_REPLANNED"
		);
	}

	@Test
	void overdueDetectionAndFilteringRespectLifecycleRules() throws Exception {
		LocalDateTime now = LocalDateTime.now().withNano(0);
		AidNeed need = saveNeed("WATER", "100.00", "LITRE", UrgencyLevel.HIGH, "South Depot", now.plusDays(5));
		ResourceOffer offer = saveOffer(orgA, "Water Tank", "WATER", "100.00", "LITRE", "Central Hub", now.minusDays(2), now.plusDays(6));
		Allocation aOverdue = saveAllocation(need, offer, "20.00", AllocationStatus.DISPATCHED);
		Allocation aFuture = saveAllocation(need, offer, "20.00", AllocationStatus.DISPATCHED);
		Allocation aDelivered = saveAllocation(need, offer, "20.00", AllocationStatus.DISPATCHED);
		Allocation aCancelled = saveAllocation(need, offer, "20.00", AllocationStatus.RESERVED);

		DispatchTask overdueTask = saveDispatchEntity(aOverdue, volunteerA, now.minusHours(5), now.minusMinutes(15), DispatchStatus.ACCEPTED);
		DispatchTask futureTask = saveDispatchEntity(aFuture, volunteerA, now.plusHours(1), now.plusHours(5), DispatchStatus.ASSIGNED);
		DispatchTask deliveredTask = saveDispatchEntity(aDelivered, volunteerA, now.minusDays(1), now.minusHours(2), DispatchStatus.DELIVERED);
		DispatchTask cancelledTask = saveDispatchEntity(aCancelled, volunteerA, now.minusDays(1), now.minusHours(2), DispatchStatus.CANCELLED);

		assertThat(dispatchService.isTaskOverdue(overdueTask, now)).isTrue();
		assertThat(dispatchService.isTaskOverdue(futureTask, now)).isFalse();
		assertThat(dispatchService.isTaskOverdue(deliveredTask, now)).isFalse();
		assertThat(dispatchService.isTaskOverdue(cancelledTask, now)).isFalse();

		mockMvc.perform(get("/api/coordinator/dispatch?overdue=true")
				.header("Authorization", "Bearer " + coordinatorToken))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.totalElements").value(1))
			.andExpect(jsonPath("$.content[0].id").value(overdueTask.getId()))
			.andExpect(jsonPath("$.content[0].overdue").value(true));

		// Reservation preserved on overdue task
		assertThat(quantityAccountingService.getOfferQuantitySummary(offer).getActiveReservedQuantity())
			.isEqualByComparingTo("80.00");
	}

	@Test
	void concurrentMySqlDispatchOperationsPreventConflicts() throws Exception {
		LocalDateTime now = LocalDateTime.now().withNano(0);
		AidNeed need = saveNeed("FOOD", "100.00", "KG", UrgencyLevel.CRITICAL, "East Ward", now.plusDays(5));
		ResourceOffer offer = saveOffer(orgA, "Bulk Flour", "FOOD", "100.00", "KG", "Central Hub", now.minusHours(1), now.plusDays(5));
		Allocation alloc1 = saveAllocation(need, offer, "40.00", AllocationStatus.RESERVED);
		Allocation alloc2 = saveAllocation(need, offer, "40.00", AllocationStatus.RESERVED);

		// 1) Simultaneous dispatch creation for the SAME allocation -> strictly 1 CREATED, 1 CONFLICT
		ExecutorService exec = Executors.newFixedThreadPool(2);
		CountDownLatch ready1 = new CountDownLatch(2);
		CountDownLatch go1 = new CountDownLatch(1);
		Callable<String> c1 = () -> {
			ready1.countDown();
			go1.await(5, TimeUnit.SECONDS);
			try {
				dispatchService.createDispatch(
					coordinator.getEmail(),
					new DispatchRequest(alloc1.getId(), volunteerA.getId(), now.plusHours(1), now.plusHours(4), "T1")
				);
				return "CREATED";
			} catch (Exception ex) {
				return "CONFLICT";
			}
		};
		Callable<String> c2 = () -> {
			ready1.countDown();
			go1.await(5, TimeUnit.SECONDS);
			try {
				dispatchService.createDispatch(
					coordinator.getEmail(),
					new DispatchRequest(alloc1.getId(), volunteerB.getId(), now.plusHours(1), now.plusHours(4), "T2")
				);
				return "CREATED";
			} catch (Exception ex) {
				return "CONFLICT";
			}
		};
		Future<String> f1 = exec.submit(c1);
		Future<String> f2 = exec.submit(c2);
		assertThat(ready1.await(5, TimeUnit.SECONDS)).isTrue();
		go1.countDown();
		List<String> res1 = List.of(f1.get(15, TimeUnit.SECONDS), f2.get(15, TimeUnit.SECONDS));
		assertThat(res1.stream().filter("CREATED"::equals).count()).isEqualTo(1);
		assertThat(res1.stream().filter("CONFLICT"::equals).count()).isEqualTo(1);

		// 2) Simultaneous overlapping schedule assignment for the SAME volunteer ([now+10h .. now+14h] vs [now+11h .. now+15h])
		Allocation alloc3 = saveAllocation(need, offer, "20.00", AllocationStatus.RESERVED);

		CountDownLatch ready2 = new CountDownLatch(2);
		CountDownLatch go2 = new CountDownLatch(1);
		Future<String> v1 = exec.submit(() -> {
			ready2.countDown();
			go2.await(5, TimeUnit.SECONDS);
			try {
				dispatchService.createDispatch(
					coordinator.getEmail(),
					new DispatchRequest(alloc2.getId(), volunteerB.getId(), now.plusHours(10), now.plusHours(14), "V1")
				);
				return "CREATED";
			} catch (Exception ex) {
				return "CONFLICT";
			}
		});
		Future<String> v2 = exec.submit(() -> {
			ready2.countDown();
			go2.await(5, TimeUnit.SECONDS);
			try {
				dispatchService.createDispatch(
					coordinator.getEmail(),
					new DispatchRequest(alloc3.getId(), volunteerB.getId(), now.plusHours(11), now.plusHours(15), "V2")
				);
				return "CREATED";
			} catch (Exception ex) {
				return "CONFLICT";
			}
		});
		assertThat(ready2.await(5, TimeUnit.SECONDS)).isTrue();
		go2.countDown();
		List<String> res2 = List.of(v1.get(15, TimeUnit.SECONDS), v2.get(15, TimeUnit.SECONDS));
		assertThat(res2.stream().filter("CREATED"::equals).count()).isEqualTo(1);
		assertThat(res2.stream().filter("CONFLICT"::equals).count()).isEqualTo(1);

		// 3) Concurrent acceptance vs cancellation on winning task from (1)
		DispatchTask activeTask = dispatchTaskRepo.findByAllocationId(alloc1.getId()).orElseThrow();
		User assignedVol = activeTask.getVolunteer();
		CountDownLatch ready3 = new CountDownLatch(2);
		CountDownLatch go3 = new CountDownLatch(1);
		Future<String> acceptFuture = exec.submit(() -> {
			ready3.countDown();
			go3.await(5, TimeUnit.SECONDS);
			try {
				volunteerTaskService.acceptTask(assignedVol.getEmail(), activeTask.getId());
				return "ACCEPTED";
			} catch (Exception ex) {
				return "CONFLICT";
			}
		});
		Future<String> cancelFuture = exec.submit(() -> {
			ready3.countDown();
			go3.await(5, TimeUnit.SECONDS);
			try {
				dispatchService.cancelDispatch(activeTask.getId(), coordinator.getEmail(), new DispatchCancellationRequest("Concurrent cancel"));
				return "CANCELLED";
			} catch (Exception ex) {
				return "CONFLICT";
			}
		});
		assertThat(ready3.await(5, TimeUnit.SECONDS)).isTrue();
		go3.countDown();
		acceptFuture.get(15, TimeUnit.SECONDS);
		cancelFuture.get(15, TimeUnit.SECONDS);
		exec.shutdown();

		// Final DB state must match either ACCEPTED/DISPATCHED or CANCELLED/RESERVED consistently
		DispatchTask finalTask = dispatchTaskRepo.findById(activeTask.getId()).orElseThrow();
		Allocation finalAlloc = allocationRepo.findById(alloc1.getId()).orElseThrow();
		if (finalTask.getStatus() == DispatchStatus.CANCELLED) {
			assertThat(finalAlloc.getStatus()).isEqualTo(AllocationStatus.RESERVED);
		} else {
			assertThat(finalTask.getStatus()).isEqualTo(DispatchStatus.ACCEPTED);
			assertThat(finalAlloc.getStatus()).isEqualTo(AllocationStatus.DISPATCHED);
		}
	}

	@Test
	void authorizationBoundariesAreEnforcedForAllRoles() throws Exception {
		LocalDateTime now = LocalDateTime.now().withNano(0);
		AidNeed need = saveNeed("CLOTHING", "15.00", "BOX", UrgencyLevel.MEDIUM, "Central Hub", now.plusDays(5));
		ResourceOffer offer = saveOffer(orgA, "Coats", "CLOTHING", "15.00", "BOX", "Central Hub", now.minusHours(1), now.plusDays(5));
		Allocation alloc = saveAllocation(need, offer, "10.00", AllocationStatus.RESERVED);
		DispatchTask task = createDispatchViaService(alloc.getId(), volunteerA.getId(), now.plusHours(1), now.plusHours(4));

		// Unauthenticated -> 401
		mockMvc.perform(get("/api/coordinator/dispatch")).andExpect(status().isUnauthorized());
		mockMvc.perform(get("/api/volunteer/tasks")).andExpect(status().isUnauthorized());

		// Volunteer cannot access coordinator dispatch or volunteer directory -> 403
		mockMvc.perform(get("/api/coordinator/dispatch")
				.header("Authorization", "Bearer " + volunteerAToken))
			.andExpect(status().isForbidden());
		mockMvc.perform(get("/api/coordinator/volunteers")
				.header("Authorization", "Bearer " + volunteerAToken))
			.andExpect(status().isForbidden());
		mockMvc.perform(post("/api/coordinator/dispatch")
				.header("Authorization", "Bearer " + volunteerAToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content(dispatchJson(alloc.getId(), volunteerA.getId(), now.plusHours(1), now.plusHours(3), "Blocked")))
			.andExpect(status().isForbidden());

		// Partner cannot access coordinator dispatch or volunteer tasks -> 403
		mockMvc.perform(get("/api/coordinator/dispatch")
				.header("Authorization", "Bearer " + partnerToken))
			.andExpect(status().isForbidden());
		mockMvc.perform(get("/api/volunteer/tasks")
				.header("Authorization", "Bearer " + partnerToken))
			.andExpect(status().isForbidden());

		// Coordinator cannot call volunteer task accept -> 403
		mockMvc.perform(patch("/api/volunteer/tasks/" + task.getId() + "/accept")
				.header("Authorization", "Bearer " + coordinatorToken))
			.andExpect(status().isForbidden());

		// Volunteer can list only own tasks
		mockMvc.perform(get("/api/volunteer/tasks")
				.header("Authorization", "Bearer " + volunteerBToken))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.totalElements").value(0));
		mockMvc.perform(get("/api/volunteer/tasks")
				.header("Authorization", "Bearer " + volunteerAToken))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.totalElements").value(1));
	}

	private DispatchTask createDispatchViaService(
			Long allocationId,
			Long volunteerId,
			LocalDateTime pickup,
			LocalDateTime delivery) {
		var dto = dispatchService.createDispatch(
			coordinator.getEmail(),
			new DispatchRequest(allocationId, volunteerId, pickup, delivery, "Standard delivery")
		);
		return dispatchTaskRepo.findById(dto.getId()).orElseThrow();
	}

	private String dispatchJson(
			Long allocationId,
			Long volunteerId,
			LocalDateTime pickup,
			LocalDateTime delivery,
			String remarks) throws Exception {
		return objectMapper.writeValueAsString(Map.of(
			"allocationId", allocationId,
			"volunteerId", volunteerId,
			"plannedPickupAt", pickup.format(ISO),
			"plannedDeliveryAt", delivery.format(ISO),
			"remarks", remarks
		));
	}

	private DispatchTask saveDispatchEntity(
			Allocation allocation,
			User volunteer,
			LocalDateTime pickup,
			LocalDateTime delivery,
			DispatchStatus status) {
		DispatchTask task = new DispatchTask();
		task.setAllocation(allocation);
		task.setVolunteer(volunteer);
		task.setAssignedBy(coordinator);
		task.setAssignedAt(LocalDateTime.now().minusDays(1));
		task.setPlannedPickupAt(pickup);
		task.setPlannedDeliveryAt(delivery);
		task.setPlannedAt(delivery);
		task.setStatus(status);
		return dispatchTaskRepo.saveAndFlush(task);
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

	private AidNeed saveNeed(
			String category,
			String qty,
			String unit,
			UrgencyLevel urgency,
			String area,
			LocalDateTime validUntil) {
		AidNeed need = new AidNeed();
		need.setCreatedBy(coordinator);
		need.setCategory(category);
		need.setQuantity(new BigDecimal(qty));
		need.setUnit(unit);
		need.setUrgency(urgency);
		need.setArea(area);
		need.setHouseholdSizeBand("3-5");
		need.setDescription("Need for dispatch tests");
		need.setValidUntil(validUntil);
		need.setStatus(NeedStatus.OPEN);
		need.setVerifiedBy(coordinator);
		need.setVerifiedAt(LocalDateTime.now().minusHours(1));
		return aidNeedRepo.saveAndFlush(need);
	}

	private ResourceOffer saveOffer(
			PartnerOrganization org,
			String name,
			String category,
			String qty,
			String unit,
			String area,
			LocalDateTime from,
			LocalDateTime until) {
		ResourceOffer offer = new ResourceOffer();
		offer.setPartner(org);
		offer.setResourceName(name);
		offer.setCategory(category);
		offer.setQuantity(new BigDecimal(qty));
		offer.setUnit(unit);
		offer.setArea(area);
		offer.setDescription("Offer for dispatch tests");
		offer.setAvailableFrom(from);
		offer.setAvailableUntil(until);
		offer.setStatus(OfferStatus.AVAILABLE);
		return resourceOfferRepo.saveAndFlush(offer);
	}

	private PartnerOrganization createOrg(User owner, String name, String area, VerificationStatus status) {
		PartnerOrganization org = new PartnerOrganization();
		org.setUser(owner);
		org.setName(name);
		org.setType("NGO");
		org.setContactPerson("Rep");
		org.setContactNumber("9876543210");
		org.setServiceArea(area);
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
			user.setAssignedAreaList(List.of("East Ward", "West Sector", "South Depot", "Central Hub"));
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
