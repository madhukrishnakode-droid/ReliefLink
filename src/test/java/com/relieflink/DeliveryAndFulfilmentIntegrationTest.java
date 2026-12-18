package com.relieflink;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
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
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.relieflink.dto.AcknowledgementCodeRequest;
import com.relieflink.dto.DeliveryReviewRequest;
import com.relieflink.dto.QuantitySummaryDTO;
import com.relieflink.models.AidNeed;
import com.relieflink.models.Allocation;
import com.relieflink.models.AllocationStatus;
import com.relieflink.models.AuditEvent;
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
import com.relieflink.services.AcknowledgementService;
import com.relieflink.services.DeliveryProofService;
import com.relieflink.services.QuantityAccountingService;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class DeliveryAndFulfilmentIntegrationTest {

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
	private AcknowledgementService acknowledgementService;

	@Autowired
	private DeliveryProofService deliveryProofService;

	@Autowired
	private QuantityAccountingService quantityAccountingService;

	private final ObjectMapper objectMapper = new ObjectMapper();
	private static final DateTimeFormatter ISO = DateTimeFormatter.ISO_LOCAL_DATE_TIME;

	private User coordinator;
	private User partnerUser;
	private User otherPartnerUser;
	private User volunteer1;
	private User volunteer2;

	private String adminToken;
	private String coordinatorToken;
	private String partnerToken;
	private String otherPartnerToken;
	private String vol1Token;
	private String vol2Token;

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

		createUser("Platform Admin", "admin.m8@relieflink.org", "Pass@1234", Role.ADMIN);
		coordinator = createUser("Field Coordinator", "coord.m8@relieflink.org", "Pass@1234", Role.COORDINATOR);
		partnerUser = createUser("Relief Partner", "partner.m8@relieflink.org", "Pass@1234", Role.PARTNER);
		otherPartnerUser = createUser("Other Partner", "other.m8@relieflink.org", "Pass@1234", Role.PARTNER);
		volunteer1 = createUser("Volunteer One", "vol1.m8@relieflink.org", "Pass@1234", Role.VOLUNTEER);
		volunteer2 = createUser("Volunteer Two", "vol2.m8@relieflink.org", "Pass@1234", Role.VOLUNTEER);

		adminToken = login("admin.m8@relieflink.org", "Pass@1234");
		coordinatorToken = login("coord.m8@relieflink.org", "Pass@1234");
		partnerToken = login("partner.m8@relieflink.org", "Pass@1234");
		otherPartnerToken = login("other.m8@relieflink.org", "Pass@1234");
		vol1Token = login("vol1.m8@relieflink.org", "Pass@1234");
		vol2Token = login("vol2.m8@relieflink.org", "Pass@1234");
	}

	@Test
	void completeOperationalWorkflowEndToEndVerifiesFulfilmentAndAuditIntegrity() throws Exception {
		// 1. Partner registers organization
		MvcResult orgRes = mockMvc.perform(post("/api/partners")
				.header("Authorization", "Bearer " + partnerToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content(objectMapper.writeValueAsString(Map.of(
					"name", "Core Humanitarian Supply",
					"type", "NGO",
					"contactPerson", "Meera",
					"contactNumber", "9876543210",
					"serviceArea", "Central Hub"
				))))
			.andExpect(status().isCreated())
			.andReturn();
		long orgId = objectMapper.readTree(orgRes.getResponse().getContentAsString()).get("id").asLong();

		// 2. Admin verifies organization
		mockMvc.perform(patch("/api/admin/partners/" + orgId + "/approve")
				.header("Authorization", "Bearer " + adminToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"remarks\":\"Verified for operations\"}"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.verificationStatus").value("VERIFIED"));

		// 3. Coordinator registers community need of 100 KG
		LocalDateTime now = LocalDateTime.now().withNano(0);
		MvcResult needRes = mockMvc.perform(post("/api/coordinator/needs")
				.header("Authorization", "Bearer " + coordinatorToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content(objectMapper.writeValueAsString(Map.of(
					"category", "FOOD",
					"quantity", 100,
					"unit", "KG",
					"urgency", "CRITICAL",
					"area", "East Coastal Ward",
					"householdSizeBand", "3-5",
					"description", "Emergency grain ration",
					"validUntil", now.plusDays(7).format(ISO)
				))))
			.andExpect(status().isCreated())
			.andReturn();
		long needId = objectMapper.readTree(needRes.getResponse().getContentAsString()).get("id").asLong();

		// 4. Coordinator verifies need -> OPEN
		mockMvc.perform(patch("/api/coordinator/needs/" + needId + "/verify")
				.header("Authorization", "Bearer " + coordinatorToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"remarks\":\"Verified\"}"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.status").value("OPEN"));

		// 5. Verified partner publishes compatible 100 KG FOOD offer
		MvcResult offerRes = mockMvc.perform(post("/api/partner/offers")
				.header("Authorization", "Bearer " + partnerToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content(objectMapper.writeValueAsString(Map.of(
					"resourceName", "Rice Sacks",
					"category", "FOOD",
					"quantity", 100,
					"unit", "KG",
					"area", "Central Hub",
					"description", "Fortified rice sacks",
					"availableFrom", now.minusHours(2).format(ISO),
					"availableUntil", now.plusDays(7).format(ISO)
				))))
			.andExpect(status().isCreated())
			.andReturn();
		long offerId = objectMapper.readTree(offerRes.getResponse().getContentAsString()).get("id").asLong();

		// 6 & 7. Coordinator creates 60 KG and 40 KG allocations
		long alloc1Id = createAllocation(needId, offerId, 60, "e2e-60");
		long alloc2Id = createAllocation(needId, offerId, 40, "e2e-40");

		// 8. Coordinator assigns dispatch tasks to volunteers 1 and 2
		long d1Id = createDispatch(alloc1Id, volunteer1.getId(), now.plusHours(1), now.plusHours(5));
		long d2Id = createDispatch(alloc2Id, volunteer2.getId(), now.plusHours(1), now.plusHours(5));

		// 9. Volunteers accept their assigned tasks
		mockMvc.perform(patch("/api/volunteer/tasks/" + d1Id + "/accept")
				.header("Authorization", "Bearer " + vol1Token))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.status").value("ACCEPTED"));
		mockMvc.perform(patch("/api/volunteer/tasks/" + d2Id + "/accept")
				.header("Authorization", "Bearer " + vol2Token))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.status").value("ACCEPTED"));

		// 10. Volunteer 1 confirms pickup of 60 KG
		mockMvc.perform(patch("/api/volunteer/tasks/" + d1Id + "/pickup")
				.header("Authorization", "Bearer " + vol1Token)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"remarks\":\"Loaded at Central Hub Bay 1\"}"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.status").value("PICKED_UP"))
			.andExpect(jsonPath("$.pickedUpAt").isNotEmpty());

		// 11. Volunteer 1 reports delivery of 60 KG
		mockMvc.perform(patch("/api/volunteer/tasks/" + d1Id + "/deliver")
				.header("Authorization", "Bearer " + vol1Token)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"deliveredQty\":60,\"remarks\":\"Handed over to ward committee\"}"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.status").value("DELIVERED"))
			.andExpect(jsonPath("$.reportedDeliveredQty").value(60));

		// 12. Verify reported delivery alone does NOT fulfil the need or allocation
		AidNeed afterReport = aidNeedRepo.findById(needId).orElseThrow();
		assertThat(afterReport.getStatus()).isEqualTo(NeedStatus.OPEN);
		QuantitySummaryDTO summaryAfterReport = quantityAccountingService.getNeedQuantitySummary(afterReport);
		assertThat(summaryAfterReport.getVerifiedDeliveredQuantity()).isEqualByComparingTo("0.00");
		assertThat(summaryAfterReport.getActiveReservedQuantity()).isEqualByComparingTo("100.00");

		// Unverified delivery MUST NOT appear in partner verified contributions
		mockMvc.perform(get("/api/partner/contributions")
				.header("Authorization", "Bearer " + partnerToken))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.totalElements").value(0));

		// 13. Coordinator generates 6-digit ack code (with no-store header), Volunteer 1 verifies
		MvcResult ackGenRes = mockMvc.perform(post("/api/coordinator/dispatch/" + d1Id + "/acknowledgement-code")
				.header("Authorization", "Bearer " + coordinatorToken))
			.andExpect(status().isOk())
			.andExpect(header().string("Cache-Control", org.hamcrest.Matchers.containsString("no-store")))
			.andExpect(jsonPath("$.acknowledgementCode").value(org.hamcrest.Matchers.matchesPattern("\\d{6}")))
			.andReturn();
		String plaintextCode = objectMapper.readTree(ackGenRes.getResponse().getContentAsString()).get("acknowledgementCode").asText();

		// DB must NOT contain plaintext code
		DeliveryProof storedProof1 = deliveryProofRepo.findByDispatchId(d1Id).orElseThrow();
		assertThat(storedProof1.getAcknowledgementCodeHash()).isNotEqualTo(plaintextCode);
		assertThat(storedProof1.getAcknowledgementCodeHash()).startsWith("$2");

		// Volunteer details must NOT expose code or hash
		String volTaskJson = mockMvc.perform(get("/api/volunteer/tasks/" + d1Id)
				.header("Authorization", "Bearer " + vol1Token))
			.andExpect(status().isOk())
			.andReturn().getResponse().getContentAsString();
		assertThat(volTaskJson).doesNotContain(plaintextCode);
		assertThat(volTaskJson).doesNotContain("acknowledgementCodeHash");

		// Volunteer 1 submits ack code -> VERIFIED + CONFIRMED + Alloc FULFILLED + Need PARTIALLY_FULFILLED
		mockMvc.perform(post("/api/volunteer/tasks/" + d1Id + "/acknowledge")
				.header("Authorization", "Bearer " + vol1Token)
				.contentType(MediaType.APPLICATION_JSON)
				.content(objectMapper.writeValueAsString(Map.of("acknowledgementCode", plaintextCode))))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.dispatchStatus").value("CONFIRMED"))
			.andExpect(jsonPath("$.allocationStatus").value("FULFILLED"))
			.andExpect(jsonPath("$.verificationStatus").value("VERIFIED"))
			.andExpect(jsonPath("$.verificationMethod").value("ACKNOWLEDGEMENT_CODE"))
			.andExpect(jsonPath("$.needFulfilment.verifiedDeliveredQuantity").value(60))
			.andExpect(jsonPath("$.needFulfilment.remainingUnfulfilledQuantity").value(40))
			.andExpect(jsonPath("$.needFulfilment.activeReservedQuantity").value(40))
			.andExpect(jsonPath("$.needFulfilment.fulfilmentStatus").value("PARTIALLY_FULFILLED"));

		// 14. Confirm Need is PARTIALLY_FULFILLED
		assertThat(aidNeedRepo.findById(needId).orElseThrow().getStatus()).isEqualTo(NeedStatus.PARTIALLY_FULFILLED);

		// 15 & 16. Volunteer 2 confirms pickup & records delivery of 40 KG
		mockMvc.perform(patch("/api/volunteer/tasks/" + d2Id + "/pickup")
				.header("Authorization", "Bearer " + vol2Token))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.status").value("PICKED_UP"));
		mockMvc.perform(patch("/api/volunteer/tasks/" + d2Id + "/deliver")
				.header("Authorization", "Bearer " + vol2Token)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"deliveredQty\":40,\"remarks\":\"Delivered second batch\"}"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.status").value("DELIVERED"));

		// 17. Volunteer 2 submits delivery proof -> UNDER_REVIEW; Coordinator reviews & confirms
		mockMvc.perform(post("/api/volunteer/tasks/" + d2Id + "/proof")
				.header("Authorization", "Bearer " + vol2Token)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"remarks\":\"Signed community logbook #88\",\"acknowledgementNotes\":\"Ward officer signed\"}"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.verificationStatus").value("UNDER_REVIEW"))
			.andExpect(jsonPath("$.dispatchStatus").value("DELIVERED"));

		mockMvc.perform(patch("/api/coordinator/deliveries/" + d2Id + "/confirm")
				.header("Authorization", "Bearer " + coordinatorToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"reviewRemarks\":\"Verified logbook signature with ward center\"}"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.dispatchStatus").value("CONFIRMED"))
			.andExpect(jsonPath("$.allocationStatus").value("FULFILLED"))
			.andExpect(jsonPath("$.verificationStatus").value("VERIFIED"))
			.andExpect(jsonPath("$.verificationMethod").value("COORDINATOR_REVIEW"))
			.andExpect(jsonPath("$.needFulfilment.verifiedDeliveredQuantity").value(100))
			.andExpect(jsonPath("$.needFulfilment.activeReservedQuantity").value(0))
			.andExpect(jsonPath("$.needFulfilment.remainingUnfulfilledQuantity").value(0))
			.andExpect(jsonPath("$.needFulfilment.fulfilmentStatus").value("FULFILLED"));

		// 18-22. Verify final Need, Offer, Allocation, and Dispatch states
		AidNeed finalNeed = aidNeedRepo.findById(needId).orElseThrow();
		ResourceOffer finalOffer = resourceOfferRepo.findById(offerId).orElseThrow();
		assertThat(finalNeed.getStatus()).isEqualTo(NeedStatus.FULFILLED);
		assertThat(finalNeed.getQuantity()).isEqualByComparingTo("100.00");
		assertThat(finalOffer.getQuantity()).isEqualByComparingTo("100.00");
		assertThat(finalOffer.getStatus()).isEqualTo(OfferStatus.EXHAUSTED);

		QuantitySummaryDTO offerSummary = quantityAccountingService.getOfferQuantitySummary(finalOffer);
		assertThat(offerSummary.getActiveReservedQuantity()).isEqualByComparingTo("0.00");
		assertThat(offerSummary.getVerifiedDeliveredQuantity()).isEqualByComparingTo("100.00");
		assertThat(offerSummary.getRemainingAllocatableQuantity()).isEqualByComparingTo("0.00");

		// 23. Partner contribution history displays both verified deliveries
		createVerifiedOrg(otherPartnerUser, "Other Relief Org", "South Hub");
		mockMvc.perform(get("/api/partner/contributions")
				.header("Authorization", "Bearer " + partnerToken))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.totalElements").value(2));
		mockMvc.perform(get("/api/partner/contributions")
				.header("Authorization", "Bearer " + otherPartnerToken))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.totalElements").value(0));

		// 24. Audit history contains full trail without exposing plaintext codes
		List<AuditEvent> allAudits = auditEventRepo.findAll();
		assertThat(allAudits).extracting(AuditEvent::getAction).contains(
			"RESOURCE_PICKED_UP", "RESOURCE_DELIVERED",
			"ACKNOWLEDGEMENT_CODE_GENERATED", "ACKNOWLEDGEMENT_VERIFIED",
			"DELIVERY_PROOF_SUBMITTED", "DELIVERY_CONFIRMED",
			"ALLOCATION_FULFILLED", "NEED_PARTIALLY_FULFILLED", "NEED_FULFILLED"
		);
		assertThat(allAudits)
			.allMatch(event -> event.getDescription() == null || !event.getDescription().contains(plaintextCode));
	}

	@Test
	void pickupDeliveryDiscrepancyMultipartUploadAndRejectionResubmissionEnforceRules() throws Exception {
		LocalDateTime now = LocalDateTime.now().withNano(0);
		PartnerOrganization org = createVerifiedOrg(partnerUser, "Alpha Goods", "Central Hub");
		AidNeed need = saveNeed("HYGIENE", "20.00", "KIT", UrgencyLevel.HIGH, "West Sector", now.plusDays(5), NeedStatus.OPEN);
		ResourceOffer offer = saveOffer(org, "Hygiene Kits", "HYGIENE", "20.00", "KIT", "Central Hub", now.minusHours(1), now.plusDays(5), OfferStatus.AVAILABLE);
		Allocation alloc = saveAllocation(need, offer, "20.00", AllocationStatus.DISPATCHED);
		DispatchTask task = saveDispatch(alloc, volunteer1, DispatchStatus.ASSIGNED, now.plusHours(1), now.plusHours(5));

		// Cannot pick up ASSIGNED task without accept -> 409
		mockMvc.perform(patch("/api/volunteer/tasks/" + task.getId() + "/pickup")
				.header("Authorization", "Bearer " + vol1Token))
			.andExpect(status().isConflict());

		// Volunteer 1 accepts -> another volunteer cannot confirm pickup -> 403
		mockMvc.perform(patch("/api/volunteer/tasks/" + task.getId() + "/accept")
				.header("Authorization", "Bearer " + vol1Token))
			.andExpect(status().isOk());
		mockMvc.perform(patch("/api/volunteer/tasks/" + task.getId() + "/pickup")
				.header("Authorization", "Bearer " + vol2Token))
			.andExpect(status().isForbidden());

		// Cannot record delivery before pickup -> 409
		mockMvc.perform(patch("/api/volunteer/tasks/" + task.getId() + "/deliver")
				.header("Authorization", "Bearer " + vol1Token)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"deliveredQty\":20}"))
			.andExpect(status().isConflict());

		// Valid pickup -> repeated pickup -> 409
		mockMvc.perform(patch("/api/volunteer/tasks/" + task.getId() + "/pickup")
				.header("Authorization", "Bearer " + vol1Token))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.status").value("PICKED_UP"));
		mockMvc.perform(patch("/api/volunteer/tasks/" + task.getId() + "/pickup")
				.header("Authorization", "Bearer " + vol1Token))
			.andExpect(status().isConflict());

		// Invalid deliveredQty: > allocated (25 > 20 -> 400), short (15 < 20 -> 409 routing to discrepancy)
		mockMvc.perform(patch("/api/volunteer/tasks/" + task.getId() + "/deliver")
				.header("Authorization", "Bearer " + vol1Token)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"deliveredQty\":25}"))
			.andExpect(status().isBadRequest());
		mockMvc.perform(patch("/api/volunteer/tasks/" + task.getId() + "/deliver")
				.header("Authorization", "Bearer " + vol1Token)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"deliveredQty\":15}"))
			.andExpect(status().isConflict());

		// Deliver full 20 -> DELIVERED
		mockMvc.perform(patch("/api/volunteer/tasks/" + task.getId() + "/deliver")
				.header("Authorization", "Bearer " + vol1Token)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"deliveredQty\":20,\"remarks\":\"Delivered kits\"}"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.status").value("DELIVERED"));

		// Coordinator cannot manually confirm without evidence -> 409
		mockMvc.perform(patch("/api/coordinator/deliveries/" + task.getId() + "/confirm")
				.header("Authorization", "Bearer " + coordinatorToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"reviewRemarks\":\"Attempting rubber stamp\"}"))
			.andExpect(status().isConflict());

		// Unsupported file extension/type (.exe / application/octet-stream) rejected -> 415
		MockMultipartFile exeFile = new MockMultipartFile(
			"file", "bad.exe", "application/octet-stream", "MZfake".getBytes(StandardCharsets.UTF_8)
		);
		mockMvc.perform(multipart("/api/volunteer/tasks/" + task.getId() + "/proof")
				.file(exeFile)
				.param("remarks", "Trying unsafe file")
				.header("Authorization", "Bearer " + vol1Token))
			.andExpect(status().isUnsupportedMediaType());

		// Valid PDF multipart upload -> 200 UNDER_REVIEW
		byte[] pdfHeader = "%PDF-1.4\n%ReliefLink Test Receipt".getBytes(StandardCharsets.UTF_8);
		MockMultipartFile pdfFile = new MockMultipartFile("file", "receipt.pdf", "application/pdf", pdfHeader);
		mockMvc.perform(multipart("/api/volunteer/tasks/" + task.getId() + "/proof")
				.file(pdfFile)
				.param("remarks", "Signed receipt uploaded")
				.header("Authorization", "Bearer " + vol1Token))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.verificationStatus").value("UNDER_REVIEW"))
			.andExpect(jsonPath("$.evidenceFileName").isNotEmpty());

		// Coordinator retrieves evidence; other volunteer cannot -> 403
		mockMvc.perform(get("/api/coordinator/deliveries/" + task.getId() + "/evidence")
				.header("Authorization", "Bearer " + coordinatorToken))
			.andExpect(status().isOk());
		mockMvc.perform(get("/api/volunteer/tasks/" + task.getId() + "/evidence")
				.header("Authorization", "Bearer " + vol2Token))
			.andExpect(status().isForbidden());

		// Coordinator rejects evidence -> REJECTED while dispatch stays DELIVERED & reservation remains intact
		mockMvc.perform(patch("/api/coordinator/deliveries/" + task.getId() + "/reject")
				.header("Authorization", "Bearer " + coordinatorToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"reason\":\"Receipt page blurred\"}"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.verificationStatus").value("REJECTED"))
			.andExpect(jsonPath("$.dispatchStatus").value("DELIVERED"))
			.andExpect(jsonPath("$.rejectionReason").value("Receipt page blurred"));
		assertThat(quantityAccountingService.getOfferQuantitySummary(offer).getActiveReservedQuantity())
			.isEqualByComparingTo("20.00");

		// Volunteer resubmits corrected evidence -> UNDER_REVIEW
		mockMvc.perform(post("/api/volunteer/tasks/" + task.getId() + "/proof")
				.header("Authorization", "Bearer " + vol1Token)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"remarks\":\"Clear receipt scan uploaded\",\"acknowledgementNotes\":\"Signed by warden\"}"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.verificationStatus").value("UNDER_REVIEW"));

		// Volunteer reports unresolved discrepancy -> blocks coordinator manual confirm (409) and reserves remain intact
		mockMvc.perform(post("/api/volunteer/tasks/" + task.getId() + "/discrepancy")
				.header("Authorization", "Bearer " + vol1Token)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"issueType\":\"DAMAGED_RESOURCES\",\"actualDeliveredQty\":18,\"remarks\":\"2 kits damaged\"}"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.hasDiscrepancy").value(true));

		mockMvc.perform(patch("/api/coordinator/deliveries/" + task.getId() + "/confirm")
				.header("Authorization", "Bearer " + coordinatorToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"reviewRemarks\":\"Should be blocked\"}"))
			.andExpect(status().isConflict());
		assertThat(quantityAccountingService.getOfferQuantitySummary(offer).getActiveReservedQuantity())
			.isEqualByComparingTo("20.00");
	}

	@Test
	void acknowledgementAttemptLimitsPersistenceRegenerationAndExpiryWork() throws Exception {
		LocalDateTime now = LocalDateTime.now().withNano(0);
		PartnerOrganization org = createVerifiedOrg(partnerUser, "Care Org", "Central Hub");
		AidNeed need = saveNeed("WATER", "50.00", "LITRE", UrgencyLevel.MEDIUM, "South Ward", now.plusDays(5), NeedStatus.OPEN);
		ResourceOffer offer = saveOffer(org, "Drinking Water", "WATER", "50.00", "LITRE", "Central Hub", now.minusHours(1), now.plusDays(5), OfferStatus.AVAILABLE);
		Allocation alloc = saveAllocation(need, offer, "50.00", AllocationStatus.DISPATCHED);
		DispatchTask task = saveDispatch(alloc, volunteer1, DispatchStatus.DELIVERED, now.minusHours(3), now.minusHours(1));
		task.setPickedUpAt(now.minusHours(2));
		task.setDeliveredAt(now);
		task.setReportedDeliveredQty(new BigDecimal("50.00"));
		dispatchTaskRepo.saveAndFlush(task);

		// Volunteer & Partner cannot generate ack code -> 403
		mockMvc.perform(post("/api/coordinator/dispatch/" + task.getId() + "/acknowledgement-code")
				.header("Authorization", "Bearer " + vol1Token))
			.andExpect(status().isForbidden());
		mockMvc.perform(post("/api/coordinator/dispatch/" + task.getId() + "/acknowledgement-code")
				.header("Authorization", "Bearer " + partnerToken))
			.andExpect(status().isForbidden());

		// Generate code #1, then regenerate code #2 -> code #1 must fail!
		String code1 = objectMapper.readTree(
			mockMvc.perform(post("/api/coordinator/dispatch/" + task.getId() + "/acknowledgement-code")
					.header("Authorization", "Bearer " + coordinatorToken))
				.andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString()
		).get("acknowledgementCode").asText();

		String code2 = objectMapper.readTree(
			mockMvc.perform(post("/api/coordinator/dispatch/" + task.getId() + "/acknowledgement-code")
					.header("Authorization", "Bearer " + coordinatorToken))
				.andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString()
		).get("acknowledgementCode").asText();

		// Submitting invalidated code1 increments persistent attempt count (REQUIRES_NEW) even though tx throws 400
		mockMvc.perform(post("/api/volunteer/tasks/" + task.getId() + "/acknowledge")
				.header("Authorization", "Bearer " + vol1Token)
				.contentType(MediaType.APPLICATION_JSON)
				.content(objectMapper.writeValueAsString(Map.of("acknowledgementCode", code1))))
			.andExpect(status().isBadRequest());
		assertThat(deliveryProofRepo.findByDispatchId(task.getId()).orElseThrow().getAcknowledgementAttemptCount())
			.isEqualTo(1);

		// 4 more failed attempts reach maxAttempts = 5 -> 429 on 5th failed attempt and subsequent attempt even with valid code
		for (int i = 2; i <= 4; i++) {
			mockMvc.perform(post("/api/volunteer/tasks/" + task.getId() + "/acknowledge")
					.header("Authorization", "Bearer " + vol1Token)
					.contentType(MediaType.APPLICATION_JSON)
					.content("{\"acknowledgementCode\":\"000000\"}"))
				.andExpect(status().isBadRequest());
		}
		mockMvc.perform(post("/api/volunteer/tasks/" + task.getId() + "/acknowledge")
				.header("Authorization", "Bearer " + vol1Token)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"acknowledgementCode\":\"000000\"}"))
			.andExpect(status().is(429));
		mockMvc.perform(post("/api/volunteer/tasks/" + task.getId() + "/acknowledge")
				.header("Authorization", "Bearer " + vol1Token)
				.contentType(MediaType.APPLICATION_JSON)
				.content(objectMapper.writeValueAsString(Map.of("acknowledgementCode", code2))))
			.andExpect(status().is(429));

		// Regenerate #3, expire it manually -> rejected as expired (409)
		String code3 = objectMapper.readTree(
			mockMvc.perform(post("/api/coordinator/dispatch/" + task.getId() + "/acknowledgement-code")
					.header("Authorization", "Bearer " + coordinatorToken))
				.andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString()
		).get("acknowledgementCode").asText();

		DeliveryProof proof = deliveryProofRepo.findByDispatchId(task.getId()).orElseThrow();
		proof.setAcknowledgementExpiresAt(now.minusMinutes(1));
		deliveryProofRepo.saveAndFlush(proof);

		mockMvc.perform(post("/api/volunteer/tasks/" + task.getId() + "/acknowledge")
				.header("Authorization", "Bearer " + vol1Token)
				.contentType(MediaType.APPLICATION_JSON)
				.content(objectMapper.writeValueAsString(Map.of("acknowledgementCode", code3))))
			.andExpect(status().isConflict());

		// Remaining 2 generations (#4, #5) succeed, 6th hits 429 limit
		for (int g = 4; g <= 5; g++) {
			mockMvc.perform(post("/api/coordinator/dispatch/" + task.getId() + "/acknowledgement-code")
					.header("Authorization", "Bearer " + coordinatorToken))
				.andExpect(status().isOk());
		}
		mockMvc.perform(post("/api/coordinator/dispatch/" + task.getId() + "/acknowledgement-code")
				.header("Authorization", "Bearer " + coordinatorToken))
			.andExpect(status().is(429));
	}

	@Test
	void concurrentMySqlVerificationPreventsDuplicateFulfilment() throws Exception {
		LocalDateTime now = LocalDateTime.now().withNano(0);
		PartnerOrganization org = createVerifiedOrg(partnerUser, "Concurrent Relief", "Central Hub");
		AidNeed need = saveNeed("FOOD", "60.00", "KG", UrgencyLevel.CRITICAL, "East Ward", now.plusDays(4), NeedStatus.OPEN);
		ResourceOffer offer = saveOffer(org, "Grain Reserve", "FOOD", "60.00", "KG", "Central Hub", now.minusHours(1), now.plusDays(5), OfferStatus.AVAILABLE);
		Allocation alloc = saveAllocation(need, offer, "60.00", AllocationStatus.DISPATCHED);
		DispatchTask task = saveDispatch(alloc, volunteer1, DispatchStatus.DELIVERED, now.minusHours(2), now.plusHours(3));
		task.setPickedUpAt(now.minusHours(1));
		task.setDeliveredAt(now);
		task.setReportedDeliveredQty(new BigDecimal("60.00"));
		dispatchTaskRepo.saveAndFlush(task);

		var ackResp = acknowledgementService.generateAcknowledgementCode(task.getId(), coordinator.getEmail());
		String code = ackResp.getAcknowledgementCode();

		// Volunteer also submits proof so both ack code & coordinator confirm are simultaneously eligible
		deliveryProofService.submitDeliveryProof(
			task.getId(),
			volunteer1.getEmail(),
			new com.relieflink.dto.DeliveryProofRequest("Proof attached", null, null),
			null
		);

		ExecutorService exec = Executors.newFixedThreadPool(2);
		CountDownLatch ready = new CountDownLatch(2);
		CountDownLatch go = new CountDownLatch(1);

		Future<String> ackFuture = exec.submit(() -> {
			ready.countDown();
			go.await(5, TimeUnit.SECONDS);
			try {
				acknowledgementService.submitAcknowledgementCode(
					task.getId(),
					volunteer1.getEmail(),
					new AcknowledgementCodeRequest(code)
				);
				return "VERIFIED";
			} catch (Exception ex) {
				return "CONFLICT";
			}
		});
		Future<String> coordFuture = exec.submit(() -> {
			ready.countDown();
			go.await(5, TimeUnit.SECONDS);
			try {
				deliveryProofService.confirmDelivery(
					task.getId(),
					coordinator.getEmail(),
					new DeliveryReviewRequest("Concurrent coordinator review")
				);
				return "VERIFIED";
			} catch (Exception ex) {
				return "CONFLICT";
			}
		});

		assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
		go.countDown();
		List<String> outcomes = List.of(ackFuture.get(15, TimeUnit.SECONDS), coordFuture.get(15, TimeUnit.SECONDS));
		exec.shutdown();

		// Strictly ONE verification wins; Need verified delivered is 60 KG (never 120 KG!)
		assertThat(outcomes.stream().filter("VERIFIED"::equals).count()).isEqualTo(1);
		assertThat(outcomes.stream().filter("CONFLICT"::equals).count()).isEqualTo(1);

		AidNeed finalNeed = aidNeedRepo.findById(need.getId()).orElseThrow();
		assertThat(finalNeed.getStatus()).isEqualTo(NeedStatus.FULFILLED);
		QuantitySummaryDTO summary = quantityAccountingService.getNeedQuantitySummary(finalNeed);
		assertThat(summary.getVerifiedDeliveredQuantity()).isEqualByComparingTo("60.00");
		assertThat(summary.getActiveReservedQuantity()).isEqualByComparingTo("0.00");
	}

	private long createAllocation(long needId, long offerId, double qty, String reqId) throws Exception {
		MvcResult res = mockMvc.perform(post("/api/coordinator/allocations")
				.header("Authorization", "Bearer " + coordinatorToken)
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
				.header("Authorization", "Bearer " + coordinatorToken)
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
		need.setDescription("Need for M8 verification");
		need.setValidUntil(validUntil);
		need.setStatus(status);
		need.setVerifiedBy(coordinator);
		need.setVerifiedAt(LocalDateTime.now().minusHours(2));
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
		offer.setDescription("Offer for M8 verification");
		offer.setAvailableFrom(from);
		offer.setAvailableUntil(until);
		offer.setStatus(status);
		return resourceOfferRepo.saveAndFlush(offer);
	}

	private PartnerOrganization createVerifiedOrg(User owner, String name, String area) {
		PartnerOrganization org = new PartnerOrganization();
		org.setUser(owner);
		org.setName(name);
		org.setType("NGO");
		org.setContactPerson("Rep");
		org.setContactNumber("9876543210");
		org.setServiceArea(area);
		org.setVerificationStatus(VerificationStatus.VERIFIED);
		return partnerRepo.save(org);
	}

	private User createUser(String name, String email, String rawPassword, Role role) {
		User user = new User();
		user.setName(name);
		user.setEmail(email);
		user.setPasswordHash(passwordEncoder.encode(rawPassword));
		user.setRole(role);
		if (role == Role.COORDINATOR) {
			user.setAssignedAreaList(List.of("East Coastal Ward", "Central Hub", "West Sector", "South Ward", "East Ward"));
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
