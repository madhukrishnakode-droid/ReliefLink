package com.relieflink;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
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
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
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
import com.relieflink.services.ReportExportService;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ReportsAndAnalyticsIntegrationTest {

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

	@Autowired
	private ReportExportService reportExportService;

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

		createUser("Platform Admin", "admin.m10@relieflink.org", "Pass@1234", Role.ADMIN);
		coordinator = createUser("Field Coordinator", "coord.m10@relieflink.org", "Pass@1234", Role.COORDINATOR);
		partnerUser1 = createUser("Partner One", "partner1.m10@relieflink.org", "Pass@1234", Role.PARTNER);
		partnerUser2 = createUser("Partner Two", "partner2.m10@relieflink.org", "Pass@1234", Role.PARTNER);
		volunteer1 = createUser("Volunteer One", "vol1.m10@relieflink.org", "Pass@1234", Role.VOLUNTEER);
		volunteer2 = createUser("Volunteer Two", "vol2.m10@relieflink.org", "Pass@1234", Role.VOLUNTEER);

		adminToken = login("admin.m10@relieflink.org", "Pass@1234");
		coordToken = login("coord.m10@relieflink.org", "Pass@1234");
		partner1Token = login("partner1.m10@relieflink.org", "Pass@1234");
		partner2Token = login("partner2.m10@relieflink.org", "Pass@1234");
		vol1Token = login("vol1.m10@relieflink.org", "Pass@1234");
	}

	@Test
	void authorizationFilterValidationAndPartnerIsolationWork() throws Exception {
		// Unauthenticated -> 401
		mockMvc.perform(get("/api/reports/overview")).andExpect(status().isUnauthorized());
		mockMvc.perform(get("/api/reports/fulfilment/export")).andExpect(status().isUnauthorized());
		mockMvc.perform(get("/api/partner/reports/contributions")).andExpect(status().isUnauthorized());

		// Cross-role -> 403
		mockMvc.perform(get("/api/reports/overview").header("Authorization", "Bearer " + partner1Token))
			.andExpect(status().isForbidden());
		mockMvc.perform(get("/api/reports/needs/export").header("Authorization", "Bearer " + partner1Token))
			.andExpect(status().isForbidden());
		mockMvc.perform(get("/api/reports/overview").header("Authorization", "Bearer " + vol1Token))
			.andExpect(status().isForbidden());
		mockMvc.perform(get("/api/partner/reports/contributions").header("Authorization", "Bearer " + vol1Token))
			.andExpect(status().isForbidden());
		mockMvc.perform(get("/api/partner/reports/contributions/export").header("Authorization", "Bearer " + vol1Token))
			.andExpect(status().isForbidden());
		mockMvc.perform(get("/api/partner/reports/contributions").header("Authorization", "Bearer " + coordToken))
			.andExpect(status().isForbidden());

		// Invalid filter values -> 400 / 404
		mockMvc.perform(get("/api/reports/needs")
				.header("Authorization", "Bearer " + coordToken)
				.param("from", "2026-12-20")
				.param("to", "2026-12-10"))
			.andExpect(status().isBadRequest());
		mockMvc.perform(get("/api/reports/needs")
				.header("Authorization", "Bearer " + coordToken)
				.param("category", "INVALID_CAT"))
			.andExpect(status().isBadRequest());
		mockMvc.perform(get("/api/reports/needs")
				.header("Authorization", "Bearer " + coordToken)
				.param("unit", "GALLONS"))
			.andExpect(status().isBadRequest());
		mockMvc.perform(get("/api/reports/needs")
				.header("Authorization", "Bearer " + coordToken)
				.param("sort", "unknownField,desc"))
			.andExpect(status().isBadRequest());
		mockMvc.perform(get("/api/reports/overview")
				.header("Authorization", "Bearer " + coordToken)
				.param("partnerId", "999999"))
			.andExpect(status().isNotFound());
		mockMvc.perform(get("/api/reports/overview")
				.header("Authorization", "Bearer " + coordToken)
				.param("volunteerId", String.valueOf(partnerUser1.getId())))
			.andExpect(status().isBadRequest());
		mockMvc.perform(get("/api/reports/fulfilment")
				.header("Authorization", "Bearer " + coordToken)
				.param("mode", "INVALID_MODE"))
			.andExpect(status().isBadRequest());
		mockMvc.perform(get("/api/reports/trends")
				.header("Authorization", "Bearer " + coordToken)
				.param("grouping", "HOURLY"))
			.andExpect(status().isBadRequest());
		mockMvc.perform(get("/api/reports/unknown-report/export")
				.header("Authorization", "Bearer " + coordToken))
			.andExpect(status().isBadRequest());

		// Missing partner organization handled gracefully with 200 & empty results
		mockMvc.perform(get("/api/partner/reports/contributions")
				.header("Authorization", "Bearer " + partner1Token))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.summary.organizationProfileExists").value(false))
			.andExpect(jsonPath("$.totalElements").value(0));

		// Partner isolation: Partner 1 has verified delivery, Partner 2 sees 0 even if passing partnerId param
		PartnerOrganization org1 = savePartnerOrg(partnerUser1, "Alpha Org", VerificationStatus.VERIFIED);
		PartnerOrganization org2 = savePartnerOrg(partnerUser2, "Beta Org", VerificationStatus.VERIFIED);
		LocalDateTime now = LocalDateTime.now().withNano(0);
		AidNeed need = saveNeed("FOOD", "40.00", "KG", UrgencyLevel.HIGH, "East Ward", now.plusDays(4), NeedStatus.FULFILLED);
		ResourceOffer offer1 = saveOffer(org1, "Rice Bags", "FOOD", "40.00", "KG", "Central", now.minusHours(2), now.plusDays(5), OfferStatus.EXHAUSTED);
		Allocation alloc1 = saveAllocation(need, offer1, "40.00", AllocationStatus.FULFILLED);
		DispatchTask task1 = saveDispatch(alloc1, volunteer1, DispatchStatus.CONFIRMED, now.minusHours(3), now.plusHours(1), now.minusHours(1));
		saveVerifiedProof(task1, now.minusMinutes(30));

		mockMvc.perform(get("/api/partner/reports/contributions")
				.header("Authorization", "Bearer " + partner2Token)
				.param("partnerId", String.valueOf(org1.getId())))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.summary.organizationName").value("Beta Org"))
			.andExpect(jsonPath("$.totalElements").value(0));

		mockMvc.perform(get("/api/partner/reports/contributions")
				.header("Authorization", "Bearer " + partner1Token))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.totalElements").value(1))
			.andExpect(jsonPath("$.unitSummaries[0].verifiedDeliveredQuantity").value(40.00));

		// Clean org2 unused check satisfied
		assertThat(org2.getId()).isNotNull();
	}

	@Test
	void csvSecurityFormulaInjectionEscapingLimitAndAuditWork() throws Exception {
		PartnerOrganization org1 = savePartnerOrg(partnerUser1, "Safe Relief, \"HQ\"", VerificationStatus.VERIFIED);
		LocalDateTime now = LocalDateTime.now().withNano(0);
		saveOffer(org1, "=CMD|' /C calc'!A0, \"Quoted\"\nLine2", "FOOD", "50.00", "KG", "+SUM(A1:A2)", now.minusHours(1), now.plusDays(3), OfferStatus.AVAILABLE);
		saveOffer(org1, "-10+20", "WATER", "25.00", "LITRE", "@evilArea", now.minusHours(1), now.plusDays(3), OfferStatus.AVAILABLE);

		long auditBefore = auditEventRepo.count();
		MvcResult csvRes = mockMvc.perform(get("/api/admin/reports/resources/export")
				.header("Authorization", "Bearer " + adminToken))
			.andExpect(status().isOk())
			.andExpect(header().string("X-Content-Type-Options", "nosniff"))
			.andExpect(header().string("Cache-Control", "no-store"))
			.andReturn();

		String contentType = csvRes.getResponse().getContentType();
		String disposition = csvRes.getResponse().getHeader("Content-Disposition");
		String csvBody = new String(csvRes.getResponse().getContentAsByteArray(), StandardCharsets.UTF_8);

		assertThat(contentType).contains("text/csv").contains("UTF-8");
		assertThat(disposition).contains("attachment").contains("relieflink-resource-utilization-").contains(".csv");
		// Formula injection neutralized cleanly while preserving RFC-4180 quotes and numeric columns
		assertThat(csvBody).contains("\"'=CMD|' /C calc'!A0, \"\"Quoted\"\"\nLine2\"");
		assertThat(csvBody).contains("\"'+SUM(A1:A2)\"");
		assertThat(csvBody).contains("\"'-10+20\"");
		assertThat(csvBody).contains("\"'@evilArea\"");
		assertThat(csvBody).contains(",50.00,");
		assertThat(csvBody).doesNotContain("Pass@1234").doesNotContain("passwordHash");

		// AuditEvent recorded without storing CSV payload
		List<AuditEvent> audits = auditEventRepo.findAll();
		assertThat(audits.size()).isEqualTo(auditBefore + 1);
		AuditEvent exportAudit = audits.get(audits.size() - 1);
		assertThat(exportAudit.getAction()).isEqualTo("REPORT_EXPORTED");
		assertThat(exportAudit.getDescription()).contains("resources").doesNotContain("'=CMD");

		// Enforce export size limit (2 offers > maxExportRows=1 -> 413 Payload Too Large, zero new audit event!)
		long auditBeforeLimitFail = auditEventRepo.count();
		try {
			ReflectionTestUtils.setField(reportExportService, "maxExportRows", 1);
			mockMvc.perform(get("/api/admin/reports/resources/export")
					.header("Authorization", "Bearer " + adminToken))
				.andExpect(status().isPayloadTooLarge());
		} finally {
			ReflectionTestUtils.setField(reportExportService, "maxExportRows", 5000);
		}
		assertThat(auditEventRepo.count()).isEqualTo(auditBeforeLimitFail);
	}

	@Test
	void complete28StepEndToEndReportConsistencyAndMetricsVerification() throws Exception {
		// 1. Register & verify partner organization
		MvcResult orgRes = mockMvc.perform(post("/api/partners")
				.header("Authorization", "Bearer " + partner1Token)
				.contentType(MediaType.APPLICATION_JSON)
				.content(objectMapper.writeValueAsString(Map.of(
					"name", "Global Humanitarian Aid",
					"type", "NGO",
					"contactPerson", "Meera",
					"contactNumber", "9876543210",
					"serviceArea", "Central Hub"
				))))
			.andExpect(status().isCreated())
			.andReturn();
		long orgId = objectMapper.readTree(orgRes.getResponse().getContentAsString()).get("id").asLong();
		mockMvc.perform(patch("/api/admin/partners/" + orgId + "/approve")
				.header("Authorization", "Bearer " + adminToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"remarks\":\"Verified\"}"))
			.andExpect(status().isOk());

		// 2. Register & verify 100 KG FOOD need
		LocalDateTime now = LocalDateTime.now().withNano(0);
		MvcResult needRes = mockMvc.perform(post("/api/coordinator/needs")
				.header("Authorization", "Bearer " + coordToken)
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
		mockMvc.perform(patch("/api/coordinator/needs/" + needId + "/verify")
				.header("Authorization", "Bearer " + coordToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"remarks\":\"Verified need\"}"))
			.andExpect(status().isOk());

		// 3. Publish compatible 150 KG FOOD offer
		MvcResult offerRes = mockMvc.perform(post("/api/partner/offers")
				.header("Authorization", "Bearer " + partner1Token)
				.contentType(MediaType.APPLICATION_JSON)
				.content(objectMapper.writeValueAsString(Map.of(
					"resourceName", "Fortified Rice",
					"category", "FOOD",
					"quantity", 150,
					"unit", "KG",
					"area", "Central Hub",
					"description", "Rice bags",
					"availableFrom", now.minusHours(2).format(ISO),
					"availableUntil", now.plusDays(7).format(ISO)
				))))
			.andExpect(status().isCreated())
			.andReturn();
		long offerId = objectMapper.readTree(offerRes.getResponse().getContentAsString()).get("id").asLong();

		// 4-9. Allocate 60 KG, assign volunteer, accept, pickup, physically deliver -> unverified fulfilment = 0%!
		long alloc1Id = createAllocation(needId, offerId, 60, "m10-60");
		long task1Id = createDispatch(alloc1Id, volunteer1.getId(), now.plusHours(1), now.plusHours(5));
		mockMvc.perform(patch("/api/volunteer/tasks/" + task1Id + "/accept").header("Authorization", "Bearer " + vol1Token))
			.andExpect(status().isOk());
		mockMvc.perform(patch("/api/volunteer/tasks/" + task1Id + "/pickup").header("Authorization", "Bearer " + vol1Token))
			.andExpect(status().isOk());
		mockMvc.perform(patch("/api/volunteer/tasks/" + task1Id + "/deliver")
				.header("Authorization", "Bearer " + vol1Token)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"deliveredQty\":60,\"remarks\":\"Handed over at ward\"}"))
			.andExpect(status().isOk());

		mockMvc.perform(get("/api/reports/deliveries").header("Authorization", "Bearer " + coordToken))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.summary.physicallyDeliveredTasks").value(1))
			.andExpect(jsonPath("$.summary.verifiedDeliveries").value(0))
			.andExpect(jsonPath("$.summary.awaitingVerification").value(1));
		mockMvc.perform(get("/api/reports/fulfilment").header("Authorization", "Bearer " + coordToken))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.summary.averageVerifiedNeedFulfilmentPercentage").value(0))
			.andExpect(jsonPath("$.content[0].activeReservedQuantity").value(60));

		// 10-15. Verify 60 KG via ack code -> 60% fulfilment, 60 KG verified delivered, 90 KG uncommitted!
		String ackCode = objectMapper.readTree(
			mockMvc.perform(post("/api/coordinator/dispatch/" + task1Id + "/acknowledgement-code")
					.header("Authorization", "Bearer " + coordToken))
				.andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString()
		).get("acknowledgementCode").asText();
		mockMvc.perform(post("/api/volunteer/tasks/" + task1Id + "/acknowledge")
				.header("Authorization", "Bearer " + vol1Token)
				.contentType(MediaType.APPLICATION_JSON)
				.content(objectMapper.writeValueAsString(Map.of("acknowledgementCode", ackCode))))
			.andExpect(status().isOk());

		mockMvc.perform(get("/api/reports/fulfilment").header("Authorization", "Bearer " + coordToken))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.summary.averageVerifiedNeedFulfilmentPercentage").value(60))
			.andExpect(jsonPath("$.summary.fullyFulfilledNeedRate").value(0))
			.andExpect(jsonPath("$.content[0].verifiedDeliveredQuantity").value(60))
			.andExpect(jsonPath("$.content[0].remainingUnfulfilledQuantity").value(40));

		mockMvc.perform(get("/api/reports/resources").header("Authorization", "Bearer " + coordToken))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.content[0].verifiedDeliveredQuantity").value(60))
			.andExpect(jsonPath("$.content[0].remainingUncommittedQuantity").value(90))
			.andExpect(jsonPath("$.content[0].verifiedUtilizationPercentage").value(40));

		mockMvc.perform(get("/api/reports/partners").header("Authorization", "Bearer " + coordToken))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.content[0].verifiedDeliveryCount").value(1));

		mockMvc.perform(get("/api/reports/volunteers")
				.header("Authorization", "Bearer " + coordToken)
				.param("volunteerId", String.valueOf(volunteer1.getId())))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.content[0].verifiedDeliveryCount").value(1))
			.andExpect(jsonPath("$.content[0].historicalAcceptedEvents").value(1));

		// 16-23. Allocate & verify remaining 40 KG -> 100% FULFILLED, 50 KG uncommitted, Category, Area & SDG update!
		long alloc2Id = createAllocation(needId, offerId, 40, "m10-40");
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
				.content("{\"remarks\":\"Receipt photo confirmed\"}"))
			.andExpect(status().isOk());
		mockMvc.perform(patch("/api/coordinator/deliveries/" + task2Id + "/confirm")
				.header("Authorization", "Bearer " + coordToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"reviewRemarks\":\"Verified\"}"))
			.andExpect(status().isOk());

		mockMvc.perform(get("/api/reports/fulfilment").header("Authorization", "Bearer " + coordToken))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.summary.averageVerifiedNeedFulfilmentPercentage").value(100))
			.andExpect(jsonPath("$.summary.fullyFulfilledNeedRate").value(100))
			.andExpect(jsonPath("$.content[0].verifiedDeliveredQuantity").value(100))
			.andExpect(jsonPath("$.content[0].status").value("FULFILLED"));

		mockMvc.perform(get("/api/reports/resources").header("Authorization", "Bearer " + coordToken))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.content[0].verifiedDeliveredQuantity").value(100))
			.andExpect(jsonPath("$.content[0].remainingUncommittedQuantity").value(50));

		mockMvc.perform(get("/api/reports/categories")
				.header("Authorization", "Bearer " + coordToken)
				.param("category", "FOOD"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.content[0].fullyFulfilledNeeds").value(1))
			.andExpect(jsonPath("$.content[0].verifiedDeliveryCount").value(2))
			.andExpect(jsonPath("$.content[0].averageVerifiedFulfilmentPercentage").value(100));

		mockMvc.perform(get("/api/reports/areas").header("Authorization", "Bearer " + coordToken))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.content[0].area").value("East Coastal Ward"))
			.andExpect(jsonPath("$.content[0].remainingUnmetNeeds").value(0))
			.andExpect(jsonPath("$.content[0].averageVerifiedFulfilmentPercentage").value(100));

		mockMvc.perform(get("/api/reports/impact").header("Authorization", "Bearer " + coordToken))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.disclaimerLabel").value(org.hamcrest.Matchers.containsString("not official UN SDG measurements")))
			.andExpect(jsonPath("$.sdgSections[1].sdgCode").value("SDG 2"))
			.andExpect(jsonPath("$.sdgSections[1].verifiedDeliveriesCount").value(2))
			.andExpect(jsonPath("$.householdSizeBandDistribution[0].status").value("3-5"))
			.andExpect(jsonPath("$.householdSizeBandDistribution[0].count").value(1));

		// 24-27. Date-only filter & export parity
		String todayStr = LocalDate.now().toString();
		MvcResult filteredExport = mockMvc.perform(get("/api/reports/fulfilment/export")
				.header("Authorization", "Bearer " + coordToken)
				.param("from", todayStr)
				.param("to", todayStr)
				.param("category", "FOOD"))
			.andExpect(status().isOk())
			.andReturn();
		String fulfilmentCsv = new String(filteredExport.getResponse().getContentAsByteArray(), StandardCharsets.UTF_8);
		assertThat(fulfilmentCsv).contains("East Coastal Ward").contains("100.00").contains("FULFILLED");

		// 28. Add edge cases (late delivery, overdue active task, rejected evidence, expired offer, mixed unit WATER need)
		PartnerOrganization org1 = partnerRepo.findById(orgId).orElseThrow();
		saveNeed("WATER", "200.00", "LITRE", UrgencyLevel.LOW, "North Sector", now.minusHours(2), NeedStatus.OPEN);
		saveOffer(org1, "Expired Water", "WATER", "80.00", "LITRE", "Central Hub", now.minusDays(4), now.minusHours(1), OfferStatus.AVAILABLE);

		AidNeed activeWaterNeed = saveNeed("WATER", "40.00", "LITRE", UrgencyLevel.HIGH, "West Sector", now.plusDays(4), NeedStatus.OPEN);
		ResourceOffer validWaterOffer = saveOffer(org1, "Drinking Water", "WATER", "40.00", "LITRE", "Central Hub", now.minusHours(2), now.plusDays(5), OfferStatus.AVAILABLE);

		// Late delivery (delivered 2h AFTER planned deadline, not yet verified -> pending & late)
		Allocation allocLate = saveAllocation(activeWaterNeed, validWaterOffer, "20.00", AllocationStatus.DISPATCHED);
		DispatchTask lateTask = saveDispatch(allocLate, volunteer2, DispatchStatus.DELIVERED, now.minusHours(5), now.minusHours(3), now.minusHours(1));
		DeliveryProof rejectedProof = new DeliveryProof();
		rejectedProof.setDispatch(lateTask);
		rejectedProof.setVerificationStatus(DeliveryVerificationStatus.REJECTED);
		rejectedProof.setRejectionReason("Unclear receipt");
		deliveryProofRepo.saveAndFlush(rejectedProof);

		// Active overdue task (ACCEPTED, deadline passed)
		Allocation allocOverdue = saveAllocation(activeWaterNeed, validWaterOffer, "20.00", AllocationStatus.DISPATCHED);
		saveDispatch(allocOverdue, volunteer2, DispatchStatus.ACCEPTED, now.minusHours(4), now.minusHours(1), null);

		// Check Delivery Performance Report: 2 on-time (60KG + 40KG) + 1 late (20L) = 66.67% on-time rate, 1 overdue, 1 rejected
		mockMvc.perform(get("/api/reports/deliveries").header("Authorization", "Bearer " + coordToken))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.summary.physicallyDeliveredTasks").value(3))
			.andExpect(jsonPath("$.summary.verifiedDeliveries").value(2))
			.andExpect(jsonPath("$.summary.onTimeDeliveries").value(2))
			.andExpect(jsonPath("$.summary.lateDeliveries").value(1))
			.andExpect(jsonPath("$.summary.onTimeDeliveryRate").value(66.67))
			.andExpect(jsonPath("$.summary.averageLateDeliveryDelayHours").value(2))
			.andExpect(jsonPath("$.summary.currentlyOverdueTasks").value(1))
			.andExpect(jsonPath("$.summary.rejectedDeliveryEvidence").value(1));

		// Verify Dashboard (Module 9) vs Reports Overview (Module 10) parity!
		long startNs = System.nanoTime();
		MvcResult overviewRes = mockMvc.perform(get("/api/reports/overview").header("Authorization", "Bearer " + coordToken))
			.andExpect(status().isOk())
			.andReturn();
		long overviewMs = (System.nanoTime() - startNs) / 1_000_000;
		assertThat(overviewMs).isLessThan(2000L);

		MvcResult dashRes = mockMvc.perform(get("/api/coordinator/dashboard").header("Authorization", "Bearer " + coordToken))
			.andExpect(status().isOk())
			.andReturn();

		JsonNode ov = objectMapper.readTree(overviewRes.getResponse().getContentAsString());
		JsonNode dash = objectMapper.readTree(dashRes.getResponse().getContentAsString());
		assertThat(ov.get("eligibleVerifiedNeeds").asLong()).isEqualTo(dash.get("totalEligibleVerifiedNeeds").asLong());
		assertThat(ov.get("activeOpenNeeds").asLong()).isEqualTo(dash.get("openNeeds").asLong());
		assertThat(ov.get("currentlyAvailableOfferCount").asLong()).isEqualTo(dash.get("availableOffers").asLong());
		assertThat(ov.get("verifiedDeliveryCount").asLong()).isEqualTo(dash.get("verifiedDeliveries").asLong());
		assertThat(ov.get("averageVerifiedNeedFulfilmentPercentage").decimalValue())
			.isEqualByComparingTo(dash.get("averageVerifiedFulfilmentPercentage").decimalValue());
		assertThat(ov.get("fullyFulfilledNeedRate").decimalValue())
			.isEqualByComparingTo(dash.get("fullyFulfilledNeedRate").decimalValue());

		// Check Verification Activity mode on Fulfilment report does not fabricate overall fulfilment rate
		mockMvc.perform(get("/api/reports/fulfilment")
				.header("Authorization", "Bearer " + coordToken)
				.param("mode", "VERIFICATION_ACTIVITY")
				.param("from", todayStr)
				.param("to", todayStr))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.summary.periodVerifiedDeliveryCount").value(2))
			.andExpect(jsonPath("$.summary.averageVerifiedNeedFulfilmentPercentage").doesNotExist());

		// Check Trends endpoint returns chronological zero-filled buckets
		mockMvc.perform(get("/api/reports/trends")
				.header("Authorization", "Bearer " + coordToken)
				.param("grouping", "DAILY"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.grouping").value("DAILY"))
			.andExpect(jsonPath("$.series.length()").value(30));

		// Read-only invariant: calling overview + trends + impact creates ZERO audit events
		long auditsBefore = auditEventRepo.count();
		mockMvc.perform(get("/api/reports/impact").header("Authorization", "Bearer " + coordToken)).andExpect(status().isOk());
		mockMvc.perform(get("/api/reports/allocations").header("Authorization", "Bearer " + coordToken)).andExpect(status().isOk());
		assertThat(auditEventRepo.count()).isEqualTo(auditsBefore);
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
			user.setAssignedAreaList(List.of("East Coastal Ward", "Central Hub", "East Ward", "North Sector", "West Sector"));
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
			LocalDateTime delivery,
			LocalDateTime deliveredAt) {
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
		if (deliveredAt != null) {
			task.setPickedUpAt(pickup.plusMinutes(10));
			task.setDeliveredAt(deliveredAt);
			task.setReportedDeliveredQty(alloc.getAllocatedQty());
		}
		return dispatchTaskRepo.saveAndFlush(task);
	}

	private void saveVerifiedProof(DispatchTask task, LocalDateTime confirmedAt) {
		DeliveryProof proof = new DeliveryProof();
		proof.setDispatch(task);
		proof.setVerificationStatus(DeliveryVerificationStatus.VERIFIED);
		proof.setVerificationMethod(com.relieflink.models.VerificationMethod.COORDINATOR_REVIEW);
		proof.setConfirmedBy(coordinator);
		proof.setConfirmedAt(confirmedAt);
		proof.setReviewedBy(coordinator);
		proof.setReviewedAt(confirmedAt);
		deliveryProofRepo.saveAndFlush(proof);
	}
}
