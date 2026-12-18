package com.relieflink;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.relieflink.models.Role;
import com.relieflink.models.User;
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
class AdminAndRoleSeparationIntegrationTest {

	private static final DateTimeFormatter ISO = DateTimeFormatter.ISO_LOCAL_DATE_TIME;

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

	private User primaryAdmin;
	private String adminToken;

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

		primaryAdmin = createUser("System Admin", "admin@relieflink.org", "AdminPass123!", Role.ADMIN, List.of());
		adminToken = login("admin@relieflink.org", "AdminPass123!");
	}

	@Test
	void roleSeparationBlocksPublicPrivilegeEscalationAndSeparatesAdminFromCoordinator() throws Exception {
		// Public registration blocks ADMIN; COORDINATOR requires preferredServiceArea
		mockMvc.perform(post("/api/auth/register")
				.contentType(MediaType.APPLICATION_JSON)
				.content(objectMapper.writeValueAsString(Map.of(
					"name", "Public Admin",
					"email", "pub.admin@relieflink.org",
					"password", "StrongPass123!",
					"role", "ADMIN"
				))))
			.andExpect(status().isForbidden());

		mockMvc.perform(post("/api/auth/register")
				.contentType(MediaType.APPLICATION_JSON)
				.content(objectMapper.writeValueAsString(Map.of(
					"name", "Public Coord Missing Area",
					"email", "pub.coord.noarea@relieflink.org",
					"password", "StrongPass123!",
					"role", "COORDINATOR"
				))))
			.andExpect(status().isBadRequest());

		// Admin creates Field Coordinator with North Zone area
		MvcResult coordRes = mockMvc.perform(post("/api/admin/coordinators")
				.header("Authorization", "Bearer " + adminToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content(objectMapper.writeValueAsString(Map.of(
					"name", "North Field Coordinator",
					"email", "coord.north@relieflink.org",
					"password", "CoordPass123!",
					"assignedAreas", List.of("North Zone", "North Valley")
				))))
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.email").value("coord.north@relieflink.org"))
			.andExpect(jsonPath("$.active").value(true))
			.andExpect(jsonPath("$.assignedAreas[0]").value("North Zone"))
			.andExpect(jsonPath("$.assignedAreas[1]").value("North Valley"))
			.andReturn();

		long coordId = objectMapper.readTree(coordRes.getResponse().getContentAsString()).get("id").asLong();
		String coordToken = login("coord.north@relieflink.org", "CoordPass123!");

		// Admin has admin access & system-wide dashboard/reports/audit, but NOT coordinator operational endpoints
		mockMvc.perform(get("/api/admin/access").header("Authorization", "Bearer " + adminToken))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.role").value("ADMIN"));
		mockMvc.perform(get("/api/admin/dashboard").header("Authorization", "Bearer " + adminToken))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.totalCoordinators").value(1));
		mockMvc.perform(get("/api/admin/reports/overview").header("Authorization", "Bearer " + adminToken))
			.andExpect(status().isOk());
		mockMvc.perform(get("/api/admin/audit").header("Authorization", "Bearer " + adminToken))
			.andExpect(status().isOk());

		String future = LocalDateTime.now().plusDays(3).withNano(0).format(ISO);
		mockMvc.perform(post("/api/coordinator/needs")
				.header("Authorization", "Bearer " + adminToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content(objectMapper.writeValueAsString(Map.of(
					"category", "FOOD",
					"quantity", 10,
					"unit", "KG",
					"urgency", "HIGH",
					"area", "North Zone",
					"householdSizeBand", "3-5",
					"validUntil", future
				))))
			.andExpect(status().isForbidden());
		mockMvc.perform(get("/api/coordinator/dashboard").header("Authorization", "Bearer " + adminToken))
			.andExpect(status().isForbidden());

		// Coordinator CANNOT access /api/admin/** (users, coordinators, admin dashboard, admin partners, admin reports, audit)
		mockMvc.perform(get("/api/admin/users").header("Authorization", "Bearer " + coordToken))
			.andExpect(status().isForbidden());
		mockMvc.perform(get("/api/admin/coordinators").header("Authorization", "Bearer " + coordToken))
			.andExpect(status().isForbidden());
		mockMvc.perform(get("/api/admin/dashboard").header("Authorization", "Bearer " + coordToken))
			.andExpect(status().isForbidden());
		mockMvc.perform(get("/api/admin/partners").header("Authorization", "Bearer " + coordToken))
			.andExpect(status().isForbidden());
		mockMvc.perform(get("/api/admin/reports/overview").header("Authorization", "Bearer " + coordToken))
			.andExpect(status().isForbidden());
		mockMvc.perform(get("/api/admin/audit").header("Authorization", "Bearer " + coordToken))
			.andExpect(status().isForbidden());
		mockMvc.perform(put("/api/admin/coordinators/" + coordId + "/areas")
				.header("Authorization", "Bearer " + coordToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"assignedAreas\":[\"Everywhere\"]}"))
			.andExpect(status().isForbidden());
	}

	@Test
	void adminUserManagementDeactivationGuardsAndJwtInvalidationWork() throws Exception {
		User partner = createUser("Partner Alpha", "partner.alpha@relieflink.org", "PartnerPass123!", Role.PARTNER, List.of());
		User volunteer = createUser("Volunteer Active", "vol.active@relieflink.org", "VolPass123!", Role.VOLUNTEER, List.of());

		String partnerToken = login("partner.alpha@relieflink.org", "PartnerPass123!");

		// Search & filter users
		mockMvc.perform(get("/api/admin/users")
				.header("Authorization", "Bearer " + adminToken)
				.param("role", "VOLUNTEER")
				.param("search", "vol.active"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.totalElements").value(1))
			.andExpect(jsonPath("$.content[0].active").value(true));

		// Cannot deactivate self or last active Admin
		mockMvc.perform(patch("/api/admin/users/" + primaryAdmin.getId() + "/deactivate")
				.header("Authorization", "Bearer " + adminToken))
			.andExpect(status().isConflict());

		// Deactivate partner -> existing valid JWT must fail immediately and login must reject
		mockMvc.perform(patch("/api/admin/users/" + partner.getId() + "/deactivate")
				.header("Authorization", "Bearer " + adminToken))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.active").value(false));

		mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + partnerToken))
			.andExpect(status().isUnauthorized());
		mockMvc.perform(post("/api/auth/login")
				.contentType(MediaType.APPLICATION_JSON)
				.content(objectMapper.writeValueAsString(Map.of(
					"email", "partner.alpha@relieflink.org",
					"password", "PartnerPass123!"
				))))
			.andExpect(status().isUnauthorized());

		// Reactivate partner -> login works again
		mockMvc.perform(patch("/api/admin/users/" + partner.getId() + "/activate")
				.header("Authorization", "Bearer " + adminToken))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.active").value(true));

		String reactivatedToken = login("partner.alpha@relieflink.org", "PartnerPass123!");
		mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + reactivatedToken))
			.andExpect(status().isOk());

		// Deactivating a volunteer with an active dispatch task is blocked
		User coord = createUser("Area Coord", "coord.guard@relieflink.org", "CoordPass123!", Role.COORDINATOR, List.of("Guard Area"));
		String coordToken = login("coord.guard@relieflink.org", "CoordPass123!");
		String nowStart = LocalDateTime.now().minusHours(1).withNano(0).format(ISO);
		String futureEnd = LocalDateTime.now().plusDays(4).withNano(0).format(ISO);

		long orgId = readId(mockMvc.perform(post("/api/partners")
				.header("Authorization", "Bearer " + reactivatedToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content(objectMapper.writeValueAsString(Map.of(
					"name", "Guard Relief NGO",
					"type", "NGO",
					"contactPerson", "Asha",
					"contactNumber", "9876543210",
					"serviceArea", "Guard Area"
				))))
			.andExpect(status().isCreated())
			.andReturn());
		mockMvc.perform(patch("/api/admin/partners/" + orgId + "/approve")
				.header("Authorization", "Bearer " + adminToken))
			.andExpect(status().isOk());

		long needId = readId(mockMvc.perform(post("/api/coordinator/needs")
				.header("Authorization", "Bearer " + coordToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content(objectMapper.writeValueAsString(Map.of(
					"category", "FOOD",
					"quantity", 10,
					"unit", "KG",
					"urgency", "HIGH",
					"area", "Guard Area",
					"householdSizeBand", "3-5",
					"validUntil", futureEnd
				))))
			.andExpect(status().isCreated())
			.andReturn());
		mockMvc.perform(patch("/api/coordinator/needs/" + needId + "/verify")
				.header("Authorization", "Bearer " + coordToken))
			.andExpect(status().isOk());

		long offerId = readId(mockMvc.perform(post("/api/partner/offers")
				.header("Authorization", "Bearer " + reactivatedToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content(objectMapper.writeValueAsString(Map.of(
					"resourceName", "Rice",
					"category", "FOOD",
					"quantity", 10,
					"unit", "KG",
					"area", "Guard Area",
					"availableFrom", nowStart,
					"availableUntil", futureEnd
				))))
			.andExpect(status().isCreated())
			.andReturn());

		long allocId = readId(mockMvc.perform(post("/api/coordinator/allocations")
				.header("Authorization", "Bearer " + coordToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content(objectMapper.writeValueAsString(Map.of(
					"needId", needId,
					"offerId", offerId,
					"allocatedQty", 5
				))))
			.andExpect(status().isCreated())
			.andReturn());

		mockMvc.perform(post("/api/coordinator/dispatch")
				.header("Authorization", "Bearer " + coordToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content(objectMapper.writeValueAsString(Map.of(
					"allocationId", allocId,
					"volunteerId", volunteer.getId(),
					"plannedPickupAt", LocalDateTime.now().plusHours(2).withNano(0).format(ISO),
					"plannedDeliveryAt", LocalDateTime.now().plusHours(6).withNano(0).format(ISO)
				))))
			.andExpect(status().isCreated());

		mockMvc.perform(patch("/api/admin/users/" + volunteer.getId() + "/deactivate")
				.header("Authorization", "Bearer " + adminToken))
			.andExpect(status().isConflict());
		assertThat(coord.getId()).isNotNull();
	}

	@Test
	void coordinatorServiceAreasEnforceStrictOperationalReportDashboardAndNotificationIsolation() throws Exception {
		User unassignedCoord = createUser("Unassigned Coord", "coord.none@relieflink.org", "Pass@1234", Role.COORDINATOR, List.of());
		User northCoord = createUser("North Coord", "coord.n@relieflink.org", "Pass@1234", Role.COORDINATOR, List.of("Zone North"));
		User southCoord = createUser("South Coord", "coord.s@relieflink.org", "Pass@1234", Role.COORDINATOR, List.of("Zone South"));

		String noneToken = login("coord.none@relieflink.org", "Pass@1234");
		String northToken = login("coord.n@relieflink.org", "Pass@1234");
		String southToken = login("coord.s@relieflink.org", "Pass@1234");

		String future = LocalDateTime.now().plusDays(4).withNano(0).format(ISO);

		// Unassigned coordinator gets onboarding state, cannot create needs or query unauthorized areas
		mockMvc.perform(get("/api/coordinator/dashboard").header("Authorization", "Bearer " + noneToken))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.areasAssigned").value(false))
			.andExpect(jsonPath("$.totalNeeds").value(0));

		mockMvc.perform(post("/api/coordinator/needs")
				.header("Authorization", "Bearer " + noneToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content(objectMapper.writeValueAsString(Map.of(
					"category", "FOOD",
					"quantity", 15,
					"unit", "KG",
					"urgency", "HIGH",
					"area", "Zone North",
					"householdSizeBand", "3-5",
					"validUntil", future
				))))
			.andExpect(status().isForbidden());

		// North coordinator creates & verifies Zone North need; South coordinator blocked from creating/seeing it
		long northNeedId = readId(mockMvc.perform(post("/api/coordinator/needs")
				.header("Authorization", "Bearer " + northToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content(objectMapper.writeValueAsString(Map.of(
					"category", "WATER",
					"quantity", 25,
					"unit", "LITRE",
					"urgency", "CRITICAL",
					"area", "Zone North",
					"householdSizeBand", "1-2",
					"validUntil", future
				))))
			.andExpect(status().isCreated())
			.andReturn());

		mockMvc.perform(patch("/api/coordinator/needs/" + northNeedId + "/verify")
				.header("Authorization", "Bearer " + northToken))
			.andExpect(status().isOk());

		// South coordinator cannot access/verify/match/report on Zone North
		mockMvc.perform(get("/api/coordinator/needs").header("Authorization", "Bearer " + southToken))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.totalElements").value(0));
		mockMvc.perform(get("/api/coordinator/needs/" + northNeedId).header("Authorization", "Bearer " + southToken))
			.andExpect(status().isForbidden());
		mockMvc.perform(get("/api/coordinator/matching/needs").header("Authorization", "Bearer " + southToken))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.totalElements").value(0));
		mockMvc.perform(get("/api/coordinator/matching/needs/" + northNeedId + "/offers")
				.header("Authorization", "Bearer " + southToken))
			.andExpect(status().isForbidden());
		mockMvc.perform(get("/api/coordinator/dashboard").header("Authorization", "Bearer " + southToken))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.areasAssigned").value(true))
			.andExpect(jsonPath("$.totalNeeds").value(0));
		mockMvc.perform(get("/api/coordinator/reports/overview")
				.header("Authorization", "Bearer " + southToken)
				.param("area", "Zone North"))
			.andExpect(status().isForbidden());
		mockMvc.perform(get("/api/coordinator/reports/overview")
				.header("Authorization", "Bearer " + southToken))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.totalRegisteredNeeds").value(0));

		// North coordinator sees Zone North metrics & notifications; South & Unassigned coordinators received zero Zone North notifications
		mockMvc.perform(get("/api/coordinator/dashboard").header("Authorization", "Bearer " + northToken))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.areasAssigned").value(true))
			.andExpect(jsonPath("$.totalNeeds").value(1))
			.andExpect(jsonPath("$.openNeeds").value(1));
		mockMvc.perform(get("/api/notifications").header("Authorization", "Bearer " + northToken))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.content[*].type", hasItem("NEED_VERIFIED")));
		mockMvc.perform(get("/api/notifications").header("Authorization", "Bearer " + southToken))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.content[*].type", not(hasItem("NEED_VERIFIED"))));
		assertThat(notificationRepo.countByRecipientId(unassignedCoord.getId())).isZero();

		// Admin updates South coordinator's service areas to include Zone North -> access opens & notification delivered
		mockMvc.perform(put("/api/admin/coordinators/" + southCoord.getId() + "/areas")
				.header("Authorization", "Bearer " + adminToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content(objectMapper.writeValueAsString(Map.of("assignedAreas", List.of("Zone South", "Zone North")))))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.assignedAreas.length()").value(2));

		mockMvc.perform(get("/api/coordinator/needs/" + northNeedId).header("Authorization", "Bearer " + southToken))
			.andExpect(status().isOk());
		mockMvc.perform(get("/api/notifications").header("Authorization", "Bearer " + southToken))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.content[*].type", hasItem("COORDINATOR_AREAS_UPDATED")));

		// Admin overview sees all system needs
		mockMvc.perform(get("/api/admin/reports/overview").header("Authorization", "Bearer " + adminToken))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.totalRegisteredNeeds").value(1));
		assertThat(northCoord.getId()).isNotNull();
	}

	@Test
	void coordinatorPublicRegistrationApprovalRejectionResubmissionAndOperationalLockWork() throws Exception {
		// 1. Register Field Coordinator with preferred service area -> PENDING, empty authorized areas
		long applicantId = readId(mockMvc.perform(post("/api/auth/register")
				.contentType(MediaType.APPLICATION_JSON)
				.content(objectMapper.writeValueAsString(Map.of(
					"name", "Maya Applicant",
					"email", "maya.pending@relieflink.org",
					"password", "CoordPass123!",
					"role", "COORDINATOR",
					"preferredServiceArea", "East Harbor"
				))))
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.role").value("COORDINATOR"))
			.andExpect(jsonPath("$.approvalStatus").value("PENDING"))
			.andExpect(jsonPath("$.preferredServiceArea").value("East Harbor"))
			.andExpect(jsonPath("$.assignedAreas").isEmpty())
			.andReturn());

		// Admin receives notification & sees pending coordinator on dashboard/tab
		mockMvc.perform(get("/api/notifications").header("Authorization", "Bearer " + adminToken))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.content[*].type", hasItem("COORDINATOR_REGISTERED")));
		mockMvc.perform(get("/api/admin/coordinators")
				.header("Authorization", "Bearer " + adminToken)
				.param("approvalStatus", "PENDING"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.totalElements").value(1))
			.andExpect(jsonPath("$.content[0].preferredServiceArea").value("East Harbor"));
		mockMvc.perform(get("/api/admin/dashboard").header("Authorization", "Bearer " + adminToken))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.pendingCoordinators").value(1));

		// 2. Pending coordinator can sign in & read registration status, but operational APIs return 403
		String pendingToken = login("maya.pending@relieflink.org", "CoordPass123!");
		mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + pendingToken))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.approvalStatus").value("PENDING"))
			.andExpect(jsonPath("$.preferredServiceArea").value("East Harbor"));
		mockMvc.perform(get("/api/coordinator/registration/status").header("Authorization", "Bearer " + pendingToken))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.approvalStatus").value("PENDING"));
		mockMvc.perform(get("/api/coordinator/dashboard").header("Authorization", "Bearer " + pendingToken))
			.andExpect(status().isForbidden());
		mockMvc.perform(get("/api/coordinator/needs").header("Authorization", "Bearer " + pendingToken))
			.andExpect(status().isForbidden());
		mockMvc.perform(get("/api/coordinator/access").header("Authorization", "Bearer " + pendingToken))
			.andExpect(status().isForbidden());
		mockMvc.perform(get("/api/reports/overview").header("Authorization", "Bearer " + pendingToken))
			.andExpect(status().isForbidden());
		mockMvc.perform(get("/api/admin/users").header("Authorization", "Bearer " + pendingToken))
			.andExpect(status().isForbidden());

		// 3. Admin rejects registration with required reason -> coordinator sees reason and remains blocked
		mockMvc.perform(patch("/api/admin/coordinators/" + applicantId + "/reject")
				.header("Authorization", "Bearer " + adminToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"reason\":\"   \"}"))
			.andExpect(status().isBadRequest());
		mockMvc.perform(patch("/api/admin/coordinators/" + applicantId + "/reject")
				.header("Authorization", "Bearer " + adminToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"reason\":\"Missing regional endorsement\"}"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.approvalStatus").value("REJECTED"))
			.andExpect(jsonPath("$.approvalRemarks").value("Missing regional endorsement"));

		mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + pendingToken))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.approvalStatus").value("REJECTED"))
			.andExpect(jsonPath("$.approvalRemarks").value("Missing regional endorsement"));
		mockMvc.perform(get("/api/coordinator/dashboard").header("Authorization", "Bearer " + pendingToken))
			.andExpect(status().isForbidden());
		mockMvc.perform(put("/api/admin/coordinators/" + applicantId + "/areas")
				.header("Authorization", "Bearer " + adminToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"assignedAreas\":[\"East Harbor\"]}"))
			.andExpect(status().isConflict());

		// 4. Rejected coordinator updates & resubmits -> returns to PENDING and notifies Admin
		mockMvc.perform(post("/api/coordinator/registration/resubmit")
				.header("Authorization", "Bearer " + pendingToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"name\":\"Maya Harbor Lead\",\"preferredServiceArea\":\"Harbor Zone\"}"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.name").value("Maya Harbor Lead"))
			.andExpect(jsonPath("$.approvalStatus").value("PENDING"))
			.andExpect(jsonPath("$.preferredServiceArea").value("Harbor Zone"));

		mockMvc.perform(get("/api/notifications").header("Authorization", "Bearer " + adminToken))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.content[*].type", hasItem("COORDINATOR_RESUBMITTED")));

		// 5. Admin approves registration WITHOUT auto-authorizing preferred area; then assigns Harbor Zone
		mockMvc.perform(patch("/api/admin/coordinators/" + applicantId + "/approve")
				.header("Authorization", "Bearer " + adminToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"remarks\":\"Endorsed\"}"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.approvalStatus").value("APPROVED"))
			.andExpect(jsonPath("$.assignedAreas").isEmpty());

		mockMvc.perform(get("/api/coordinator/dashboard").header("Authorization", "Bearer " + pendingToken))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.areasAssigned").value(false));

		mockMvc.perform(put("/api/admin/coordinators/" + applicantId + "/areas")
				.header("Authorization", "Bearer " + adminToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"assignedAreas\":[\"Harbor Zone\"]}"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.assignedAreas[0]").value("Harbor Zone"));

		String future = LocalDateTime.now().plusDays(3).withNano(0).format(ISO);
		mockMvc.perform(post("/api/coordinator/needs")
				.header("Authorization", "Bearer " + pendingToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content(objectMapper.writeValueAsString(Map.of(
					"category", "WATER",
					"quantity", 25,
					"unit", "LITRE",
					"urgency", "HIGH",
					"area", "Harbor Zone",
					"householdSizeBand", "1-2",
					"validUntil", future
				))))
			.andExpect(status().isCreated());
		mockMvc.perform(post("/api/coordinator/needs")
				.header("Authorization", "Bearer " + pendingToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content(objectMapper.writeValueAsString(Map.of(
					"category", "WATER",
					"quantity", 25,
					"unit", "LITRE",
					"urgency", "HIGH",
					"area", "North Zone",
					"householdSizeBand", "1-2",
					"validUntil", future
				))))
			.andExpect(status().isForbidden());

		// Verify audit history & coordinator notifications recorded
		mockMvc.perform(get("/api/notifications").header("Authorization", "Bearer " + pendingToken))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.content[*].type", hasItem("COORDINATOR_REJECTED")))
			.andExpect(jsonPath("$.content[*].type", hasItem("COORDINATOR_APPROVED")));
		mockMvc.perform(get("/api/admin/audit").header("Authorization", "Bearer " + adminToken))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.content[*].action", hasItem("COORDINATOR_REGISTERED")))
			.andExpect(jsonPath("$.content[*].action", hasItem("COORDINATOR_REJECTED")))
			.andExpect(jsonPath("$.content[*].action", hasItem("COORDINATOR_RESUBMITTED")))
			.andExpect(jsonPath("$.content[*].action", hasItem("COORDINATOR_APPROVED")));
	}

	private long readId(MvcResult result) throws Exception {
		JsonNode node = objectMapper.readTree(result.getResponse().getContentAsString());
		return node.get("id").asLong();
	}

	private User createUser(
			String name,
			String email,
			String rawPassword,
			Role role,
			List<String> assignedAreas) {
		User user = new User();
		user.setName(name);
		user.setEmail(email);
		user.setPasswordHash(passwordEncoder.encode(rawPassword));
		user.setRole(role);
		user.setActive(true);
		user.setAssignedAreaList(assignedAreas);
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
}
