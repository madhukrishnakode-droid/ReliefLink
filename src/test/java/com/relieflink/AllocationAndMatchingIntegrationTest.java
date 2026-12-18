package com.relieflink;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.LocalDateTime;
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
import com.relieflink.dto.AllocationRequest;
import com.relieflink.dto.QuantitySummaryDTO;
import com.relieflink.exceptions.ConflictException;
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
import com.relieflink.services.QuantityAccountingService;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AllocationAndMatchingIntegrationTest {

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
	private QuantityAccountingService quantityAccountingService;

	private final ObjectMapper objectMapper = new ObjectMapper();

	private User coordinator;
	private User partnerUserA;
	private User partnerUserB;
	private User unverifiedPartnerUser;
	private User volunteerUser;

	private PartnerOrganization verifiedOrgA;
	private PartnerOrganization verifiedOrgB;
	private PartnerOrganization pendingOrg;

	private String coordinatorToken;
	private String partnerAToken;
	private String partnerBToken;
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

		coordinator = createUser("Field Coordinator", "coord.m6@relieflink.org", "Pass@1234", Role.COORDINATOR);
		partnerUserA = createUser("Partner Alpha", "partnera.m6@relieflink.org", "Pass@1234", Role.PARTNER);
		partnerUserB = createUser("Partner Beta", "partnerb.m6@relieflink.org", "Pass@1234", Role.PARTNER);
		unverifiedPartnerUser = createUser("Partner Pending", "pending.m6@relieflink.org", "Pass@1234", Role.PARTNER);
		volunteerUser = createUser("Volunteer One", "vol.m6@relieflink.org", "Pass@1234", Role.VOLUNTEER);

		verifiedOrgA = createOrg(partnerUserA, "Alpha Relief", "Central Zone", VerificationStatus.VERIFIED);
		verifiedOrgB = createOrg(partnerUserB, "Beta Aid", "North Zone", VerificationStatus.VERIFIED);
		pendingOrg = createOrg(unverifiedPartnerUser, "Pending Org", "Central Zone", VerificationStatus.PENDING);

		coordinatorToken = login("coord.m6@relieflink.org", "Pass@1234");
		partnerAToken = login("partnera.m6@relieflink.org", "Pass@1234");
		partnerBToken = login("partnerb.m6@relieflink.org", "Pass@1234");
		volunteerToken = login("vol.m6@relieflink.org", "Pass@1234");
	}

	@Test
	void matchingPrioritizesNeedsAndRanksCompatibleOffers() throws Exception {
		LocalDateTime now = LocalDateTime.now();

		AidNeed lowLater = saveNeed("FOOD", "50.00", "KG", UrgencyLevel.LOW, "Central Zone", now.plusDays(10), NeedStatus.OPEN);
		AidNeed criticalNeed = saveNeed("FOOD", "100.00", "KG", UrgencyLevel.CRITICAL, "Central Zone", now.plusDays(3), NeedStatus.OPEN);
		AidNeed highSooner = saveNeed("FOOD", "40.00", "KG", UrgencyLevel.HIGH, "Central Zone", now.plusDays(2), NeedStatus.OPEN);
		AidNeed pendingNeed = saveNeed("FOOD", "20.00", "KG", UrgencyLevel.CRITICAL, "Central Zone", now.plusDays(1), NeedStatus.PENDING);
		AidNeed expiredNeed = saveNeed("FOOD", "20.00", "KG", UrgencyLevel.CRITICAL, "Central Zone", now.minusHours(1), NeedStatus.OPEN);

		// Eligible needs must exclude PENDING and overdue OPEN, and order CRITICAL -> HIGH -> LOW
		mockMvc.perform(get("/api/coordinator/matching/needs")
				.header("Authorization", "Bearer " + coordinatorToken))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.totalElements").value(3))
			.andExpect(jsonPath("$.content[0].id").value(criticalNeed.getId()))
			.andExpect(jsonPath("$.content[1].id").value(highSooner.getId()))
			.andExpect(jsonPath("$.content[2].id").value(lowLater.getId()));

		// Matching offers for criticalNeed (100 KG FOOD in Central Zone):
		// Ineligible offers excluded: pending org, future availableFrom, expired, withdrawn, wrong unit (PACKET)
		saveOffer(pendingOrg, "Pending Grain", "FOOD", "100.00", "KG", "Central Zone", now.minusHours(1), now.plusDays(5), OfferStatus.AVAILABLE);
		saveOffer(verifiedOrgA, "Future Grain", "FOOD", "100.00", "KG", "Central Zone", now.plusDays(1), now.plusDays(5), OfferStatus.AVAILABLE);
		saveOffer(verifiedOrgA, "Expired Grain", "FOOD", "100.00", "KG", "Central Zone", now.minusDays(2), now.minusMinutes(5), OfferStatus.AVAILABLE);
		saveOffer(verifiedOrgA, "Withdrawn Grain", "FOOD", "100.00", "KG", "Central Zone", now.minusHours(1), now.plusDays(5), OfferStatus.WITHDRAWN);
		saveOffer(verifiedOrgA, "Packet Food", "FOOD", "100.00", "PACKET", "Central Zone", now.minusHours(1), now.plusDays(5), OfferStatus.AVAILABLE);

		// Eligible offers to rank:
		// 1) Cross-area full coverage
		ResourceOffer crossFull = saveOffer(verifiedOrgB, "Cross Full Grain", "FOOD", "150.00", "KG", "North Zone", now.minusHours(1), now.plusDays(2), OfferStatus.AVAILABLE);
		// 2) Same-area partial coverage
		ResourceOffer samePartial = saveOffer(verifiedOrgA, "Same Partial Grain", "FOOD", "60.00", "KG", "Central Zone", now.minusHours(1), now.plusDays(4), OfferStatus.AVAILABLE);
		// 3) Same-area full coverage expiring later than samePartial, but ranks higher due to fullNeedCoverage
		ResourceOffer sameFullLater = saveOffer(verifiedOrgA, "Same Full Later", "FOOD", "120.00", "KG", "Central Zone", now.minusHours(1), now.plusDays(5), OfferStatus.AVAILABLE);
		// 4) Same-area full coverage expiring earlier -> must rank #1!
		ResourceOffer sameFullEarliest = saveOffer(verifiedOrgA, "Same Full Earliest", "FOOD", "100.00", "KG", "Central Zone", now.minusHours(1), now.plusDays(3), OfferStatus.AVAILABLE);

		mockMvc.perform(get("/api/coordinator/matching/needs/" + criticalNeed.getId() + "/offers")
				.header("Authorization", "Bearer " + coordinatorToken))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.totalElements").value(4))
			.andExpect(jsonPath("$.content[0].id").value(sameFullEarliest.getId()))
			.andExpect(jsonPath("$.content[0].sameArea").value(true))
			.andExpect(jsonPath("$.content[0].fullNeedCoverage").value(true))
			.andExpect(jsonPath("$.content[1].id").value(sameFullLater.getId()))
			.andExpect(jsonPath("$.content[2].id").value(samePartial.getId()))
			.andExpect(jsonPath("$.content[2].fullNeedCoverage").value(false))
			.andExpect(jsonPath("$.content[2].maxAllocatableQuantity").value(60))
			.andExpect(jsonPath("$.content[3].id").value(crossFull.getId()))
			.andExpect(jsonPath("$.content[3].sameArea").value(false));

		// Ineligible needs return 409
		mockMvc.perform(get("/api/coordinator/matching/needs/" + pendingNeed.getId() + "/offers")
				.header("Authorization", "Bearer " + coordinatorToken))
			.andExpect(status().isConflict());
		mockMvc.perform(get("/api/coordinator/matching/needs/" + expiredNeed.getId() + "/offers")
				.header("Authorization", "Bearer " + coordinatorToken))
			.andExpect(status().isConflict());
	}

	@Test
	void partialMultipleOffersSingleOfferMultipleNeedsAndQuantityAccounting() throws Exception {
		LocalDateTime now = LocalDateTime.now();

		// Need 1: 100 KG Rice -> fulfilled partially by Offer 1 (60 KG) + Offer 2 (40 KG)
		AidNeed need1 = saveNeed("FOOD", "100.00", "KG", UrgencyLevel.HIGH, "Central Zone", now.plusDays(5), NeedStatus.OPEN);
		// Need 2: 30 KG Rice -> shares Offer 2 (remaining 60 -> 20 after Need 1, wait give Offer 2 = 100 KG)
		AidNeed need2 = saveNeed("FOOD", "30.00", "KG", UrgencyLevel.MEDIUM, "North Zone", now.plusDays(5), NeedStatus.OPEN);

		ResourceOffer offer1 = saveOffer(verifiedOrgA, "Rice Bag Batch 1", "FOOD", "60.00", "KG", "Central Zone", now.minusHours(1), now.plusDays(5), OfferStatus.AVAILABLE);
		ResourceOffer offer2 = saveOffer(verifiedOrgB, "Rice Bag Batch 2", "FOOD", "100.00", "KG", "North Zone", now.minusHours(1), now.plusDays(5), OfferStatus.AVAILABLE);
		ResourceOffer waterLitreOffer = saveOffer(verifiedOrgA, "Water Tank", "WATER", "100.00", "LITRE", "Central Zone", now.minusHours(1), now.plusDays(5), OfferStatus.AVAILABLE);
		ResourceOffer foodBoxOffer = saveOffer(verifiedOrgA, "Food Boxes", "FOOD", "20.00", "BOX", "Central Zone", now.minusHours(1), now.plusDays(5), OfferStatus.AVAILABLE);

		// Incompatible category -> 422
		mockMvc.perform(post("/api/coordinator/allocations")
				.header("Authorization", "Bearer " + coordinatorToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content(allocJson(need1.getId(), waterLitreOffer.getId(), 10, "req-mismatch-cat")))
			.andExpect(status().is(422));

		// Incompatible unit -> 422
		mockMvc.perform(post("/api/coordinator/allocations")
				.header("Authorization", "Bearer " + coordinatorToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content(allocJson(need1.getId(), foodBoxOffer.getId(), 5, "req-mismatch-unit")))
			.andExpect(status().is(422));

		// Allocate all 60 KG from Offer 1 -> Offer 1 becomes EXHAUSTED, Need 1 stays OPEN (remaining 40 KG)
		mockMvc.perform(post("/api/coordinator/allocations")
				.header("Authorization", "Bearer " + coordinatorToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content(allocJson(need1.getId(), offer1.getId(), 60, "req-1")))
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.status").value("RESERVED"))
			.andExpect(jsonPath("$.offerStatus").value("EXHAUSTED"))
			.andExpect(jsonPath("$.needStatus").value("OPEN"));

		// Allocate 40 KG from Offer 2 to Need 1 -> Need 1 fully reserved (remaining 0)
		mockMvc.perform(post("/api/coordinator/allocations")
				.header("Authorization", "Bearer " + coordinatorToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content(allocJson(need1.getId(), offer2.getId(), 40, "req-2")))
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.offerStatus").value("PARTIALLY_ALLOCATED"))
			.andExpect(jsonPath("$.crossArea").value(true));

		// Allocate 30 KG from same Offer 2 to Need 2 -> 1 offer serves multiple needs
		mockMvc.perform(post("/api/coordinator/allocations")
				.header("Authorization", "Bearer " + coordinatorToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content(allocJson(need2.getId(), offer2.getId(), 30, "req-3")))
			.andExpect(status().isCreated());

		// Need 1 is now fully reserved -> rejected from further allocation (409) & excluded from eligible needs list
		mockMvc.perform(post("/api/coordinator/allocations")
				.header("Authorization", "Bearer " + coordinatorToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content(allocJson(need1.getId(), offer2.getId(), 5, "req-over-need")))
			.andExpect(status().isConflict());

		// Overallocation beyond remaining offer quantity (30 remaining on Offer 2) rejected -> 409
		mockMvc.perform(post("/api/coordinator/allocations")
				.header("Authorization", "Bearer " + coordinatorToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content(allocJson(need2.getId(), offer2.getId(), 31, "req-over-offer")))
			.andExpect(status().isConflict());

		AidNeed refreshedNeed1 = aidNeedRepo.findById(need1.getId()).orElseThrow();
		assertThat(refreshedNeed1.getStatus()).isEqualTo(NeedStatus.OPEN);
		QuantitySummaryDTO need1Summary = quantityAccountingService.getNeedQuantitySummary(refreshedNeed1);
		assertThat(need1Summary.getActiveReservedQuantity()).isEqualByComparingTo("100.00");
		assertThat(need1Summary.getVerifiedDeliveredQuantity()).isEqualByComparingTo("0.00");
		assertThat(need1Summary.getRemainingAllocatableQuantity()).isEqualByComparingTo("0.00");
		assertThat(need1Summary.getRemainingUnfulfilledQuantity()).isEqualByComparingTo("100.00");
		assertThat(need1Summary.getAllocationIndicator()).isEqualTo("FULLY_ALLOCATED");

		// Unverified DispatchTask DELIVERED does NOT count as verified delivered!
		Allocation firstAlloc = allocationRepo.findByRequestId("req-1").orElseThrow();
		firstAlloc.setStatus(AllocationStatus.DISPATCHED);
		allocationRepo.saveAndFlush(firstAlloc);
		DispatchTask unverifiedDispatch = new DispatchTask();
		unverifiedDispatch.setAllocation(firstAlloc);
		unverifiedDispatch.setStatus(DispatchStatus.DELIVERED);
		unverifiedDispatch.setDeliveredAt(LocalDateTime.now());
		dispatchTaskRepo.saveAndFlush(unverifiedDispatch);

		QuantitySummaryDTO afterUnverifiedDispatch = quantityAccountingService.getNeedQuantitySummary(refreshedNeed1);
		assertThat(afterUnverifiedDispatch.getActiveReservedQuantity()).isEqualByComparingTo("100.00");
		assertThat(afterUnverifiedDispatch.getVerifiedDeliveredQuantity()).isEqualByComparingTo("0.00");
	}

	@Test
	void cancellationReleasesReservationAndRestoresOfferStatus() throws Exception {
		LocalDateTime now = LocalDateTime.now();
		AidNeed need = saveNeed("HYGIENE", "20.00", "KIT", UrgencyLevel.CRITICAL, "Central Zone", now.plusDays(4), NeedStatus.OPEN);
		ResourceOffer offer = saveOffer(verifiedOrgA, "Hygiene Kits", "HYGIENE", "20.00", "KIT", "Central Zone", now.minusHours(1), now.plusDays(4), OfferStatus.AVAILABLE);

		// Fractional quantity rejected for discrete KIT unit -> 400 (while offer is AVAILABLE)
		mockMvc.perform(post("/api/coordinator/allocations")
				.header("Authorization", "Bearer " + coordinatorToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content(allocJson(need.getId(), offer.getId(), 2.5, "req-frac")))
			.andExpect(status().isBadRequest());

		MvcResult createRes = mockMvc.perform(post("/api/coordinator/allocations")
				.header("Authorization", "Bearer " + coordinatorToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content(allocJson(need.getId(), offer.getId(), 20, "req-cancel-test")))
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.offerStatus").value("EXHAUSTED"))
			.andReturn();
		long allocId = objectMapper.readTree(createRes.getResponse().getContentAsString()).get("id").asLong();

		// Cancel without reason -> 400
		mockMvc.perform(patch("/api/coordinator/allocations/" + allocId + "/cancel")
				.header("Authorization", "Bearer " + coordinatorToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"reason\":\"  \"}"))
			.andExpect(status().isBadRequest());

		// Cancel succeeds -> allocation CANCELLED, offer restored to AVAILABLE, remaining = 20
		mockMvc.perform(patch("/api/coordinator/allocations/" + allocId + "/cancel")
				.header("Authorization", "Bearer " + coordinatorToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"reason\":\"Switched to closer warehouse\"}"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.status").value("CANCELLED"))
			.andExpect(jsonPath("$.offerStatus").value("AVAILABLE"))
			.andExpect(jsonPath("$.offerQuantities.remainingAllocatableQuantity").value(20))
			.andExpect(jsonPath("$.needQuantities.remainingAllocatableQuantity").value(20));

		// Re-cancelling returns 409
		mockMvc.perform(patch("/api/coordinator/allocations/" + allocId + "/cancel")
				.header("Authorization", "Bearer " + coordinatorToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"reason\":\"Duplicate cancel\"}"))
			.andExpect(status().isConflict());

		List<AuditEvent> history = auditEventRepo.findByEntityTypeAndEntityIdOrderByCreatedAtDescIdDesc("Allocation", allocId);
		assertThat(history).extracting(AuditEvent::getAction)
			.contains("RESERVATION_RELEASED", "ALLOCATION_CANCELLED", "ALLOCATION_CREATED");
	}

	@Test
	void idempotencyAndConcurrentMySqlAllocationsPreventOverallocation() throws Exception {
		LocalDateTime now = LocalDateTime.now();
		AidNeed need1 = saveNeed("WATER", "100.00", "LITRE", UrgencyLevel.HIGH, "Central Zone", now.plusDays(4), NeedStatus.OPEN);
		AidNeed need2 = saveNeed("WATER", "100.00", "LITRE", UrgencyLevel.HIGH, "Central Zone", now.plusDays(4), NeedStatus.OPEN);
		ResourceOffer offer = saveOffer(verifiedOrgA, "Purified Water", "WATER", "100.00", "LITRE", "Central Zone", now.minusHours(1), now.plusDays(4), OfferStatus.AVAILABLE);

		// Duplicate requestId replay is idempotent (only 1 allocation created)
		AllocationRequest idemReq = new AllocationRequest(need1.getId(), offer.getId(), new BigDecimal("10.00"), "same-req-key");
		var firstResp = allocationService.createAllocation(coordinator.getEmail(), idemReq);
		var replayResp = allocationService.createAllocation(coordinator.getEmail(), idemReq);
		assertThat(replayResp.getId()).isEqualTo(firstResp.getId());
		assertThat(allocationRepo.count()).isEqualTo(1);

		// Different payload reusing same requestId -> 409 ConflictException
		AllocationRequest conflictingReq = new AllocationRequest(need2.getId(), offer.getId(), new BigDecimal("10.00"), "same-req-key");
		org.assertj.core.api.Assertions.assertThatThrownBy(() -> allocationService.createAllocation(coordinator.getEmail(), conflictingReq))
			.isInstanceOf(ConflictException.class);

		// Cancel initial 10L so Offer has exact 100L for simultaneous 70L + 60L concurrency race
		allocationService.cancelAllocation(
			firstResp.getId(),
			coordinator.getEmail(),
			new com.relieflink.dto.AllocationCancellationRequest("Reset for concurrency test")
		);

		ExecutorService executor = Executors.newFixedThreadPool(2);
		CountDownLatch ready = new CountDownLatch(2);
		CountDownLatch start = new CountDownLatch(1);

		Callable<String> task70 = () -> {
			ready.countDown();
			start.await(5, TimeUnit.SECONDS);
			try {
				allocationService.createAllocation(
					coordinator.getEmail(),
					new AllocationRequest(need1.getId(), offer.getId(), new BigDecimal("70.00"), "concurrent-70")
				);
				return "CREATED";
			} catch (Exception ex) {
				return "CONFLICT:" + ex.getClass().getSimpleName();
			}
		};

		Callable<String> task60 = () -> {
			ready.countDown();
			start.await(5, TimeUnit.SECONDS);
			try {
				allocationService.createAllocation(
					coordinator.getEmail(),
					new AllocationRequest(need2.getId(), offer.getId(), new BigDecimal("60.00"), "concurrent-60")
				);
				return "CREATED";
			} catch (Exception ex) {
				return "CONFLICT:" + ex.getClass().getSimpleName();
			}
		};

		List<Future<String>> futures = new ArrayList<>();
		futures.add(executor.submit(task70));
		futures.add(executor.submit(task60));
		assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
		start.countDown();

		List<String> outcomes = new ArrayList<>();
		for (Future<String> future : futures) {
			outcomes.add(future.get(15, TimeUnit.SECONDS));
		}
		executor.shutdown();

		long createdCount = outcomes.stream().filter("CREATED"::equals).count();
		long conflictCount = outcomes.stream().filter(s -> s.startsWith("CONFLICT:")).count();
		assertThat(createdCount).isEqualTo(1);
		assertThat(conflictCount).isEqualTo(1);

		QuantitySummaryDTO offerAfter = quantityAccountingService.getOfferQuantitySummary(
			resourceOfferRepo.findById(offer.getId()).orElseThrow()
		);
		assertThat(offerAfter.getRemainingAllocatableQuantity()).isGreaterThanOrEqualTo(BigDecimal.ZERO);
		assertThat(offerAfter.getActiveReservedQuantity()).isLessThanOrEqualTo(new BigDecimal("100.00"));
	}

	@Test
	void authorizationAndPartnerAllocationIsolationAreEnforced() throws Exception {
		LocalDateTime now = LocalDateTime.now();
		AidNeed need = saveNeed("CLOTHING", "25.00", "BOX", UrgencyLevel.MEDIUM, "Central Zone", now.plusDays(4), NeedStatus.OPEN);
		ResourceOffer offerA = saveOffer(verifiedOrgA, "Winter Jackets", "CLOTHING", "25.00", "BOX", "Central Zone", now.minusHours(1), now.plusDays(4), OfferStatus.AVAILABLE);

		MvcResult res = mockMvc.perform(post("/api/coordinator/allocations")
				.header("Authorization", "Bearer " + coordinatorToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content(allocJson(need.getId(), offerA.getId(), 10, "req-auth")))
			.andExpect(status().isCreated())
			.andReturn();
		long allocId = objectMapper.readTree(res.getResponse().getContentAsString()).get("id").asLong();

		// Unauthenticated -> 401
		mockMvc.perform(get("/api/coordinator/matching/needs")).andExpect(status().isUnauthorized());
		mockMvc.perform(get("/api/partner/allocations")).andExpect(status().isUnauthorized());

		// Volunteer & Partner cannot access coordinator endpoints -> 403
		mockMvc.perform(get("/api/coordinator/matching/needs")
				.header("Authorization", "Bearer " + volunteerToken))
			.andExpect(status().isForbidden());
		mockMvc.perform(post("/api/coordinator/allocations")
				.header("Authorization", "Bearer " + partnerAToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content(allocJson(need.getId(), offerA.getId(), 5, "req-forbidden")))
			.andExpect(status().isForbidden());

		// Partner A views own allocation (non-sensitive need fields only; no createdByEmail)
		mockMvc.perform(get("/api/partner/allocations/" + allocId)
				.header("Authorization", "Bearer " + partnerAToken))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.id").value(allocId))
			.andExpect(jsonPath("$.needArea").value("Central Zone"))
			.andExpect(jsonPath("$.createdByEmail").doesNotExist());

		// Partner B cannot access Partner A's allocation -> 404
		mockMvc.perform(get("/api/partner/allocations/" + allocId)
				.header("Authorization", "Bearer " + partnerBToken))
			.andExpect(status().isNotFound());
		mockMvc.perform(get("/api/partner/allocations")
				.header("Authorization", "Bearer " + partnerBToken))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.totalElements").value(0));

		// Coordinator cannot access partner endpoints -> 403
		mockMvc.perform(get("/api/partner/allocations")
				.header("Authorization", "Bearer " + coordinatorToken))
			.andExpect(status().isForbidden());
	}

	private String allocJson(Long needId, Long offerId, double qty, String requestId) throws Exception {
		return objectMapper.writeValueAsString(Map.of(
			"needId", needId,
			"offerId", offerId,
			"allocatedQty", qty,
			"requestId", requestId
		));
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
		need.setDescription("Verified community requirement");
		need.setValidUntil(validUntil);
		need.setStatus(status);
		if (status == NeedStatus.OPEN) {
			need.setVerifiedBy(coordinator);
			need.setVerifiedAt(LocalDateTime.now().minusMinutes(5));
		}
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
			LocalDateTime until,
			OfferStatus status) {
		ResourceOffer offer = new ResourceOffer();
		offer.setPartner(org);
		offer.setResourceName(name);
		offer.setCategory(category);
		offer.setQuantity(new BigDecimal(qty));
		offer.setUnit(unit);
		offer.setArea(area);
		offer.setDescription("Partner offer supply");
		offer.setAvailableFrom(from);
		offer.setAvailableUntil(until);
		offer.setStatus(status);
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
			user.setAssignedAreaList(List.of("Central Zone", "North Zone"));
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
