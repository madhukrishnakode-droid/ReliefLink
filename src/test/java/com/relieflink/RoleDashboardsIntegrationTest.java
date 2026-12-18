package com.relieflink;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Map;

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
import com.relieflink.models.AidNeed;
import com.relieflink.models.Allocation;
import com.relieflink.models.AllocationStatus;
import com.relieflink.models.DeliveryProof;
import com.relieflink.models.DeliveryVerificationStatus;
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

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class RoleDashboardsIntegrationTest {

	private static final DateTimeFormatter ISO = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss");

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

	private final ObjectMapper objectMapper = new ObjectMapper();

	private User coordinator;
	private User partnerUser1;
	private User partnerUser2;
	private User volunteer1;
	private User volunteer2;

	private String adminToken;
	private String coordToken;
	private String partner1Token;
	private String partner2Token;
	private String vol1Token;
	private String vol2Token;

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

		createUser("Platform Admin", "admin.m9@relieflink.org", "Pass@1234", Role.ADMIN);
		coordinator = createUser("Field Coordinator", "coord.m9@relieflink.org", "Pass@1234", Role.COORDINATOR);
		partnerUser1 = createUser("Partner One", "partner1.m9@relieflink.org", "Pass@1234", Role.PARTNER);
		partnerUser2 = createUser("Partner Two", "partner2.m9@relieflink.org", "Pass@1234", Role.PARTNER);
		volunteer1 = createUser("Volunteer One", "vol1.m9@relieflink.org", "Pass@1234", Role.VOLUNTEER);
		volunteer2 = createUser("Volunteer Two", "vol2.m9@relieflink.org", "Pass@1234", Role.VOLUNTEER);

		adminToken = login("admin.m9@relieflink.org", "Pass@1234");
		coordToken = login("coord.m9@relieflink.org", "Pass@1234");
		partner1Token = login("partner1.m9@relieflink.org", "Pass@1234");
		partner2Token = login("partner2.m9@relieflink.org", "Pass@1234");
		vol1Token = login("vol1.m9@relieflink.org", "Pass@1234");
		vol2Token = login("vol2.m9@relieflink.org", "Pass@1234");
	}

	@Test
	void emptyDataMissingOrgAndReadOnlyGuaranteesWork() throws Exception {
		long auditBefore = auditEventRepo.count();
		long proofsBefore = deliveryProofRepo.count();

		mockMvc.perform(get("/api/coordinator/dashboard")
				.header("Authorization", "Bearer " + coordToken))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.totalNeeds").value(0))
			.andExpect(jsonPath("$.openNeeds").value(0))
			.andExpect(jsonPath("$.availableOffers").value(0))
			.andExpect(jsonPath("$.totalVolunteers").value(2))
			.andExpect(jsonPath("$.averageVerifiedFulfilmentPercentage").doesNotExist())
			.andExpect(jsonPath("$.fullyFulfilledNeedRate").doesNotExist())
			.andExpect(jsonPath("$.urgentNeeds.length()").value(0));

		mockMvc.perform(get("/api/partner/dashboard")
				.header("Authorization", "Bearer " + partner1Token))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.organizationProfileExists").value(false))
			.andExpect(jsonPath("$.verifiedOrganization").value(false))
			.andExpect(jsonPath("$.totalOffers").value(0))
			.andExpect(jsonPath("$.attentionItems[0].type").value("MISSING_ORGANIZATION"))
			.andExpect(jsonPath("$.attentionItems[0].targetRoute").value("/partner/organization/register"));

		mockMvc.perform(get("/api/volunteer/dashboard")
				.header("Authorization", "Bearer " + vol1Token))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.totalTasks").value(0))
			.andExpect(jsonPath("$.verifiedDeliveries").value(0))
			.andExpect(jsonPath("$.weeklyVerifiedDeliveryActivity.length()").value(4));

		assertThat(auditEventRepo.count()).isEqualTo(auditBefore);
		assertThat(deliveryProofRepo.count()).isEqualTo(proofsBefore);
	}

	@Test
	void authorizationAndRoleIsolationEnforcedStrictly() throws Exception {
		// Unauthenticated -> 401
		mockMvc.perform(get("/api/coordinator/dashboard")).andExpect(status().isUnauthorized());
		mockMvc.perform(get("/api/partner/dashboard")).andExpect(status().isUnauthorized());
		mockMvc.perform(get("/api/volunteer/dashboard")).andExpect(status().isUnauthorized());

		// Cross-role access -> 403
		mockMvc.perform(get("/api/coordinator/dashboard").header("Authorization", "Bearer " + partner1Token))
			.andExpect(status().isForbidden());
		mockMvc.perform(get("/api/coordinator/dashboard").header("Authorization", "Bearer " + vol1Token))
			.andExpect(status().isForbidden());
		mockMvc.perform(get("/api/partner/dashboard").header("Authorization", "Bearer " + coordToken))
			.andExpect(status().isForbidden());
		mockMvc.perform(get("/api/partner/dashboard").header("Authorization", "Bearer " + vol1Token))
			.andExpect(status().isForbidden());
		mockMvc.perform(get("/api/volunteer/dashboard").header("Authorization", "Bearer " + coordToken))
			.andExpect(status().isForbidden());
		mockMvc.perform(get("/api/volunteer/dashboard").header("Authorization", "Bearer " + partner1Token))
			.andExpect(status().isForbidden());

		// Partner & Volunteer data isolation
		PartnerOrganization org1 = savePartnerOrg(partnerUser1, "Org Alpha", VerificationStatus.VERIFIED);
		PartnerOrganization org2 = savePartnerOrg(partnerUser2, "Org Beta", VerificationStatus.PENDING);

		LocalDateTime now = LocalDateTime.now().withNano(0);
		AidNeed need = saveNeed("FOOD", "50.00", "KG", UrgencyLevel.HIGH, "East Ward", now.plusDays(3), NeedStatus.OPEN);
		ResourceOffer offer1 = saveOffer(org1, "Rice Bags", "FOOD", "50.00", "KG", "Central", now.minusHours(1), now.plusDays(4), OfferStatus.AVAILABLE);
		saveOffer(org2, "Pending Org Rice", "FOOD", "30.00", "KG", "West", now.minusHours(1), now.plusDays(4), OfferStatus.AVAILABLE);

		Allocation alloc1 = saveAllocation(need, offer1, "20.00", AllocationStatus.DISPATCHED);
		DispatchTask task1 = saveDispatch(alloc1, volunteer1, DispatchStatus.DELIVERED, now.minusHours(4), now.plusHours(4));
		DeliveryProof proof1 = new DeliveryProof();
		proof1.setDispatch(task1);
		proof1.setVerificationStatus(DeliveryVerificationStatus.PENDING);
		proof1.setAcknowledgementCodeHash("secret-bcrypt-hash-never-leak");
		deliveryProofRepo.saveAndFlush(proof1);

		// Partner 2 cannot see Partner 1's offers/allocations; unverified pending org has 0 availableOffers
		mockMvc.perform(get("/api/partner/dashboard")
				.header("Authorization", "Bearer " + partner2Token))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.organizationName").value("Org Beta"))
			.andExpect(jsonPath("$.verificationStatus").value("PENDING"))
			.andExpect(jsonPath("$.totalOffers").value(1))
			.andExpect(jsonPath("$.availableOffers").value(0))
			.andExpect(jsonPath("$.totalAllocations").value(0))
			.andExpect(jsonPath("$.resourceContributionSummaries[0].resourceName").value("Pending Org Rice"));

		// Volunteer 2 sees zero tasks while Volunteer 1 has 1 task (no hash leaked)
		mockMvc.perform(get("/api/volunteer/dashboard")
				.header("Authorization", "Bearer " + vol2Token))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.totalTasks").value(0))
			.andExpect(jsonPath("$.upcomingTasks.length()").value(0));

		String vol1Json = mockMvc.perform(get("/api/volunteer/dashboard")
				.header("Authorization", "Bearer " + vol1Token))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.totalTasks").value(1))
			.andExpect(jsonPath("$.pendingDeliveryVerification").value(1))
			.andReturn().getResponse().getContentAsString();
		assertThat(vol1Json).doesNotContain("secret-bcrypt-hash-never-leak");
	}

	@Test
	void endToEnd34StepDashboardConsistencyAndEdgeAccountingWork() throws Exception {
		// 1-2. Register Partner Org -> Coordinator pendingPartners increases
		MvcResult orgRes = mockMvc.perform(post("/api/partners")
				.header("Authorization", "Bearer " + partner1Token)
				.contentType(MediaType.APPLICATION_JSON)
				.content(objectMapper.writeValueAsString(Map.of(
					"name", "Core Relief",
					"type", "NGO",
					"contactPerson", "Asha",
					"contactNumber", "9876543210",
					"serviceArea", "Central Hub"
				))))
			.andExpect(status().isCreated())
			.andReturn();
		long orgId = objectMapper.readTree(orgRes.getResponse().getContentAsString()).get("id").asLong();

		mockMvc.perform(get("/api/admin/dashboard").header("Authorization", "Bearer " + adminToken))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.pendingOrganizations").value(1))
			.andExpect(jsonPath("$.verifiedOrganizations").value(0));

		mockMvc.perform(get("/api/coordinator/dashboard").header("Authorization", "Bearer " + coordToken))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.pendingPartners").value(0))
			.andExpect(jsonPath("$.verifiedPartners").value(0));

		// 3-4. Admin approves org -> Partner dashboard shows VERIFIED
		mockMvc.perform(patch("/api/admin/partners/" + orgId + "/approve")
				.header("Authorization", "Bearer " + adminToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"remarks\":\"Verified\"}"))
			.andExpect(status().isOk());

		mockMvc.perform(get("/api/partner/dashboard").header("Authorization", "Bearer " + partner1Token))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.verificationStatus").value("VERIFIED"))
			.andExpect(jsonPath("$.verifiedOrganization").value(true));

		// 5-6. Register & verify 100 KG FOOD Need -> Coord openNeeds == 1
		LocalDateTime now = LocalDateTime.now().withNano(0);
		MvcResult needRes = mockMvc.perform(post("/api/coordinator/needs")
				.header("Authorization", "Bearer " + coordToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content(objectMapper.writeValueAsString(Map.of(
					"category", "FOOD",
					"quantity", 100,
					"unit", "KG",
					"urgency", "CRITICAL",
					"area", "East Ward",
					"householdSizeBand", "3-5",
					"description", "Emergency food grain",
					"validUntil", now.plusDays(7).format(ISO)
				))))
			.andExpect(status().isCreated())
			.andReturn();
		long needId = objectMapper.readTree(needRes.getResponse().getContentAsString()).get("id").asLong();

		mockMvc.perform(patch("/api/coordinator/needs/" + needId + "/verify")
				.header("Authorization", "Bearer " + coordToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"remarks\":\"Verified\"}"))
			.andExpect(status().isOk());

		mockMvc.perform(get("/api/coordinator/dashboard").header("Authorization", "Bearer " + coordToken))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.openNeeds").value(1));

		// 7-8. Publish 100 KG FOOD Offer -> availableOffers == 1
		MvcResult offerRes = mockMvc.perform(post("/api/partner/offers")
				.header("Authorization", "Bearer " + partner1Token)
				.contentType(MediaType.APPLICATION_JSON)
				.content(objectMapper.writeValueAsString(Map.of(
					"resourceName", "Rice Sacks",
					"category", "FOOD",
					"quantity", 100,
					"unit", "KG",
					"area", "Central Hub",
					"description", "Rice",
					"availableFrom", now.minusHours(1).format(ISO),
					"availableUntil", now.plusDays(6).format(ISO)
				))))
			.andExpect(status().isCreated())
			.andReturn();
		long offerId = objectMapper.readTree(offerRes.getResponse().getContentAsString()).get("id").asLong();

		mockMvc.perform(get("/api/coordinator/dashboard").header("Authorization", "Bearer " + coordToken))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.availableOffers").value(1));

		// 9-12. Allocate 60 KG -> Coord activeAllocations=1; Partner activeReserved=60, uncommitted=40
		long alloc1Id = createAllocation(needId, offerId, 60, "m9-req-1");
		mockMvc.perform(get("/api/coordinator/dashboard").header("Authorization", "Bearer " + coordToken))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.activeAllocations").value(1))
			.andExpect(jsonPath("$.reservedAllocations").value(1));
		mockMvc.perform(get("/api/partner/dashboard").header("Authorization", "Bearer " + partner1Token))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.activeAllocations").value(1))
			.andExpect(jsonPath("$.resourceContributionSummaries[0].activeReservedQuantity").value(60))
			.andExpect(jsonPath("$.resourceContributionSummaries[0].remainingUncommittedQuantity").value(40))
			.andExpect(jsonPath("$.resourceContributionSummaries[0].currentlyAllocatableQuantity").value(40));

		// 13-16. Dispatch 60 KG & accept
		long task1Id = createDispatch(alloc1Id, volunteer1.getId(), now.plusHours(1), now.plusHours(4));
		mockMvc.perform(get("/api/volunteer/dashboard").header("Authorization", "Bearer " + vol1Token))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.assignedTasks").value(1));

		mockMvc.perform(patch("/api/volunteer/tasks/" + task1Id + "/accept")
				.header("Authorization", "Bearer " + vol1Token))
			.andExpect(status().isOk());
		mockMvc.perform(get("/api/volunteer/dashboard").header("Authorization", "Bearer " + vol1Token))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.assignedTasks").value(0))
			.andExpect(jsonPath("$.acceptedTasks").value(1));

		// 17-21. Pickup & deliver -> pendingVerification=1, verified fulfilment stays 0!
		mockMvc.perform(patch("/api/volunteer/tasks/" + task1Id + "/pickup")
				.header("Authorization", "Bearer " + vol1Token))
			.andExpect(status().isOk());
		mockMvc.perform(get("/api/volunteer/dashboard").header("Authorization", "Bearer " + vol1Token))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.pickedUpTasks").value(1));

		mockMvc.perform(patch("/api/volunteer/tasks/" + task1Id + "/deliver")
				.header("Authorization", "Bearer " + vol1Token)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"deliveredQty\":60,\"remarks\":\"Delivered\"}"))
			.andExpect(status().isOk());
		mockMvc.perform(get("/api/coordinator/dashboard").header("Authorization", "Bearer " + coordToken))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.pendingDeliveryVerification").value(1))
			.andExpect(jsonPath("$.verifiedDeliveries").value(0))
			.andExpect(jsonPath("$.overdueTasks").value(0))
			.andExpect(jsonPath("$.averageVerifiedFulfilmentPercentage").value(0));

		// 22-28. Verify delivery via ack code -> 60% PARTIALLY_FULFILLED across all 3 dashboards
		String code1 = objectMapper.readTree(
			mockMvc.perform(post("/api/coordinator/dispatch/" + task1Id + "/acknowledgement-code")
					.header("Authorization", "Bearer " + coordToken))
				.andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString()
		).get("acknowledgementCode").asText();

		mockMvc.perform(post("/api/volunteer/tasks/" + task1Id + "/acknowledge")
				.header("Authorization", "Bearer " + vol1Token)
				.contentType(MediaType.APPLICATION_JSON)
				.content(objectMapper.writeValueAsString(Map.of("acknowledgementCode", code1))))
			.andExpect(status().isOk());

		mockMvc.perform(get("/api/coordinator/dashboard").header("Authorization", "Bearer " + coordToken))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.partiallyFulfilledNeeds").value(1))
			.andExpect(jsonPath("$.averageVerifiedFulfilmentPercentage").value(60))
			.andExpect(jsonPath("$.fullyFulfilledNeedRate").value(0))
			.andExpect(jsonPath("$.verifiedDeliveries").value(1));

		mockMvc.perform(get("/api/partner/dashboard").header("Authorization", "Bearer " + partner1Token))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.verifiedDeliveries").value(1))
			.andExpect(jsonPath("$.resourceContributionSummaries[0].activeReservedQuantity").value(0))
			.andExpect(jsonPath("$.resourceContributionSummaries[0].verifiedDeliveredQuantity").value(60))
			.andExpect(jsonPath("$.recentContributions[0].verifiedDeliveredQty").value(60));

		mockMvc.perform(get("/api/volunteer/dashboard").header("Authorization", "Bearer " + vol1Token))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.verifiedDeliveries").value(1))
			.andExpect(jsonPath("$.weeklyVerifiedDeliveryActivity[3].count").value(1));

		// 29-34. Allocate & verify remaining 40 KG via coordinator review -> 100% FULFILLED
		long alloc2Id = createAllocation(needId, offerId, 40, "m9-req-2");
		long task2Id = createDispatch(alloc2Id, volunteer1.getId(), now.plusHours(6), now.plusHours(9));
		mockMvc.perform(patch("/api/volunteer/tasks/" + task2Id + "/accept").header("Authorization", "Bearer " + vol1Token))
			.andExpect(status().isOk());
		mockMvc.perform(patch("/api/volunteer/tasks/" + task2Id + "/pickup").header("Authorization", "Bearer " + vol1Token))
			.andExpect(status().isOk());
		mockMvc.perform(patch("/api/volunteer/tasks/" + task2Id + "/deliver")
				.header("Authorization", "Bearer " + vol1Token)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"deliveredQty\":40}"))
			.andExpect(status().isOk());
		mockMvc.perform(post("/api/volunteer/tasks/" + task2Id + "/proof")
				.header("Authorization", "Bearer " + vol1Token)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"remarks\":\"Signed voucher\"}"))
			.andExpect(status().isOk());
		mockMvc.perform(patch("/api/coordinator/deliveries/" + task2Id + "/confirm")
				.header("Authorization", "Bearer " + coordToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"reviewRemarks\":\"Verified\"}"))
			.andExpect(status().isOk());

		mockMvc.perform(get("/api/coordinator/dashboard").header("Authorization", "Bearer " + coordToken))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.fulfilledNeeds").value(1))
			.andExpect(jsonPath("$.openNeeds").value(0))
			.andExpect(jsonPath("$.availableOffers").value(0))
			.andExpect(jsonPath("$.exhaustedOffers").value(1))
			.andExpect(jsonPath("$.averageVerifiedFulfilmentPercentage").value(100))
			.andExpect(jsonPath("$.fullyFulfilledNeedRate").value(100))
			.andExpect(jsonPath("$.verifiedDeliveries").value(2));

		mockMvc.perform(get("/api/partner/dashboard").header("Authorization", "Bearer " + partner1Token))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.verifiedDeliveries").value(2))
			.andExpect(jsonPath("$.activeAllocations").value(0))
			.andExpect(jsonPath("$.fulfilledAllocations").value(2))
			.andExpect(jsonPath("$.resourceContributionSummaries[0].activeReservedQuantity").value(0))
			.andExpect(jsonPath("$.resourceContributionSummaries[0].verifiedDeliveredQuantity").value(100));

		// Additional edge checks: expired need (different unit LITRE), future & expired offer, overdue task, rejected proof
		PartnerOrganization org1 = partnerRepo.findByUserId(partnerUser1.getId()).orElseThrow();
		PartnerOrganization rejectedOrg = savePartnerOrg(partnerUser2, "Rejected Org", VerificationStatus.REJECTED);
		saveNeed("WATER", "200.00", "LITRE", UrgencyLevel.LOW, "North Ward", now.minusHours(2), NeedStatus.OPEN);
		saveOffer(org1, "Future Tarps", "SHELTER", "50.00", "PIECE", "Central", now.plusDays(1), now.plusDays(5), OfferStatus.AVAILABLE);
		saveOffer(org1, "Expired Cots", "SHELTER", "25.00", "PIECE", "Central", now.minusDays(5), now.minusHours(1), OfferStatus.AVAILABLE);
		saveOffer(rejectedOrg, "Unverified Water", "WATER", "100.00", "LITRE", "South", now.minusHours(1), now.plusDays(2), OfferStatus.AVAILABLE);

		AidNeed activeWaterNeed = saveNeed("WATER", "30.00", "LITRE", UrgencyLevel.HIGH, "West Ward", now.plusDays(2), NeedStatus.OPEN);
		ResourceOffer validWaterOffer = saveOffer(org1, "Clean Water", "WATER", "30.00", "LITRE", "Central", now.minusHours(1), now.plusDays(4), OfferStatus.AVAILABLE);
		Allocation allocOverdue = saveAllocation(activeWaterNeed, validWaterOffer, "15.00", AllocationStatus.DISPATCHED);
		saveDispatch(allocOverdue, volunteer2, DispatchStatus.ACCEPTED, now.minusHours(5), now.minusHours(1));

		Allocation allocRejectedProof = saveAllocation(activeWaterNeed, validWaterOffer, "15.00", AllocationStatus.DISPATCHED);
		DispatchTask rejectedTask = saveDispatch(allocRejectedProof, volunteer2, DispatchStatus.DELIVERED, now.minusHours(4), now.minusHours(1));
		DeliveryProof rejectedProof = new DeliveryProof();
		rejectedProof.setDispatch(rejectedTask);
		rejectedProof.setVerificationStatus(DeliveryVerificationStatus.REJECTED);
		rejectedProof.setRejectionReason("Blurry receipt");
		deliveryProofRepo.saveAndFlush(rejectedProof);

		// Measure dashboard latencies too
		long startNs = System.nanoTime();
		MvcResult coordFinalRes = mockMvc.perform(get("/api/coordinator/dashboard")
				.header("Authorization", "Bearer " + coordToken))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.openNeeds").value(1)) // expired OPEN need excluded from openNeeds
			.andExpect(jsonPath("$.availableOffers").value(0)) // validWaterOffer has 0 remaining allocatable qty
			.andExpect(jsonPath("$.scheduledOffers").value(1))
			.andExpect(jsonPath("$.expiredOffers").value(1))
			.andExpect(jsonPath("$.overdueTasks").value(1)) // delivered rejectedTask NOT overdue
			.andExpect(jsonPath("$.rejectedDeliveryEvidence").value(1))
			.andExpect(jsonPath("$.pendingDeliveryVerification").value(1))
			// 3 eligible verified needs: 100 KG FOOD (100%), 200 LITRE expired WATER (0%), 30 LITRE active WATER (0%) -> 33.33% (mixed units never summed!)
			.andExpect(jsonPath("$.totalEligibleVerifiedNeeds").value(3))
			.andExpect(jsonPath("$.averageVerifiedFulfilmentPercentage").value(33.33))
			.andExpect(jsonPath("$.fullyFulfilledNeedRate").value(33.33))
			.andReturn();
		long coordMs = (System.nanoTime() - startNs) / 1_000_000;
		assertThat(coordMs).isLessThan(2000L);

		JsonNode coordNode = objectMapper.readTree(coordFinalRes.getResponse().getContentAsString());
		assertThat(coordNode.get("areaFulfilment").size()).isGreaterThanOrEqualTo(2);

		// Partner expired offer shows remainingUncommittedQuantity=25 > 0 while currentlyAllocatableQuantity=0
		MvcResult partnerFinalRes = mockMvc.perform(get("/api/partner/dashboard").header("Authorization", "Bearer " + partner1Token))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.expiredOffers").value(1))
			.andExpect(jsonPath("$.scheduledOffers").value(1))
			.andReturn();
		JsonNode summaries = objectMapper.readTree(partnerFinalRes.getResponse().getContentAsString())
			.get("resourceContributionSummaries");
		JsonNode expiredCots = null;
		for (JsonNode s : summaries) {
			if ("Expired Cots".equals(s.get("resourceName").asText())) {
				expiredCots = s;
				break;
			}
		}
		assertThat(expiredCots).isNotNull();
		assertThat(expiredCots.get("remainingUncommittedQuantity").decimalValue()).isEqualByComparingTo("25.00");
		assertThat(expiredCots.get("currentlyAllocatableQuantity").decimalValue()).isEqualByComparingTo("0.00");

		// Volunteer 2 sees overdueTasks=1 and rejectedDeliveryEvidence=1
		mockMvc.perform(get("/api/volunteer/dashboard").header("Authorization", "Bearer " + vol2Token))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.overdueTasks").value(1))
			.andExpect(jsonPath("$.rejectedDeliveryEvidence").value(1))
			.andExpect(jsonPath("$.verifiedDeliveries").value(0));
	}

	private long createAllocation(long needId, long offerId, double qty, String reqId) throws Exception {
		MvcResult res = mockMvc.perform(post("/api/coordinator/allocations")
				.header("Authorization", "Bearer " + coordToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content(objectMapper.writeValueAsString(Map.of(
					"needId", needId,
					"offerId", offerId,
					"allocatedQty", qty,
					"requestId", reqId
				))))
			.andExpect(status().isCreated())
			.andReturn();
		return objectMapper.readTree(res.getResponse().getContentAsString()).get("id").asLong();
	}

	private long createDispatch(long allocId, long volId, LocalDateTime pickup, LocalDateTime delivery) throws Exception {
		MvcResult res = mockMvc.perform(post("/api/coordinator/dispatch")
				.header("Authorization", "Bearer " + coordToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content(objectMapper.writeValueAsString(Map.of(
					"allocationId", allocId,
					"volunteerId", volId,
					"plannedPickupAt", pickup.format(ISO),
					"plannedDeliveryAt", delivery.format(ISO),
					"remarks", "Deliver safely"
				))))
			.andExpect(status().isCreated())
			.andReturn();
		return objectMapper.readTree(res.getResponse().getContentAsString()).get("id").asLong();
	}

	private User createUser(String name, String email, String rawPassword, Role role) {
		User user = new User();
		user.setName(name);
		user.setEmail(email);
		user.setPasswordHash(passwordEncoder.encode(rawPassword));
		user.setRole(role);
		if (role == Role.COORDINATOR) {
			user.setAssignedAreaList(java.util.List.of("East Ward", "Central Hub", "North Ward", "West Ward"));
		}
		return userRepo.saveAndFlush(user);
	}

	private String login(String email, String password) throws Exception {
		MvcResult res = mockMvc.perform(post("/api/auth/login")
				.contentType(MediaType.APPLICATION_JSON)
				.content(objectMapper.writeValueAsString(Map.of("email", email, "password", password))))
			.andExpect(status().isOk())
			.andReturn();
		return objectMapper.readTree(res.getResponse().getContentAsString()).get("token").asText();
	}

	private PartnerOrganization savePartnerOrg(User owner, String name, VerificationStatus status) {
		PartnerOrganization org = new PartnerOrganization();
		org.setUser(owner);
		org.setName(name);
		org.setType("NGO");
		org.setContactPerson("Rep");
		org.setContactNumber("9876543210");
		org.setServiceArea("Central Hub");
		org.setVerificationStatus(status);
		if (status == VerificationStatus.VERIFIED) {
			org.setVerifiedBy(coordinator);
			org.setVerifiedAt(LocalDateTime.now().minusDays(1));
		}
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
		need.setVerifiedAt(LocalDateTime.now().minusDays(1));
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
			User volunteer,
			DispatchStatus status,
			LocalDateTime pickup,
			LocalDateTime delivery) {
		DispatchTask task = new DispatchTask();
		task.setAllocation(alloc);
		task.setVolunteer(volunteer);
		task.setAssignedBy(coordinator);
		task.setAssignedAt(pickup.minusHours(1));
		task.setPlannedPickupAt(pickup);
		task.setPlannedDeliveryAt(delivery);
		task.setPlannedAt(delivery);
		task.setStatus(status);
		if (status != DispatchStatus.ASSIGNED) {
			task.setAcceptedAt(pickup);
		}
		if (status == DispatchStatus.DELIVERED || status == DispatchStatus.CONFIRMED) {
			task.setPickedUpAt(pickup.plusMinutes(15));
			task.setDeliveredAt(delivery.minusMinutes(10));
			task.setReportedDeliveredQty(alloc.getAllocatedQty());
		}
		return dispatchTaskRepo.saveAndFlush(task);
	}
}
