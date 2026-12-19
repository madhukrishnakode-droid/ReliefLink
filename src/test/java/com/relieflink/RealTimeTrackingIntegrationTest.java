package com.relieflink;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.messaging.Message;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import com.relieflink.models.AidNeed;
import com.relieflink.models.Allocation;
import com.relieflink.models.AllocationStatus;
import com.relieflink.models.CoordinatorApprovalStatus;
import com.relieflink.models.DispatchStatus;
import com.relieflink.models.DispatchTask;
import com.relieflink.models.NeedStatus;
import com.relieflink.models.OfferStatus;
import com.relieflink.models.PartnerOrganization;
import com.relieflink.models.ResourceOffer;
import com.relieflink.models.Role;
import com.relieflink.models.TrackingSession;
import com.relieflink.models.TrackingStatus;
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
import com.relieflink.repos.TrackingLocationRepo;
import com.relieflink.repos.TrackingSessionRepo;
import com.relieflink.repos.UserRepo;
import com.relieflink.security.TrackingChannelInterceptor;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class RealTimeTrackingIntegrationTest {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private ObjectMapper objectMapper;

	@Autowired
	private PasswordEncoder passwordEncoder;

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
	private TrackingLocationRepo trackingLocationRepo;

	@Autowired
	private TrackingSessionRepo trackingSessionRepo;

	@Autowired
	private NotificationRepo notificationRepo;

	@Autowired
	private AuditEventRepo auditEventRepo;

	@Autowired
	private TrackingChannelInterceptor trackingChannelInterceptor;

	private User admin;
	private User northCoord;
	private User southCoord;
	private User partnerOwner1;
	private User partnerOwner2;
	private User volunteerA;
	private User volunteerB;

	private String adminToken;
	private String northCoordToken;
	private String southCoordToken;
	private String partner1Token;
	private String partner2Token;
	private String volunteerAToken;
	private String volunteerBToken;

	private DispatchTask northTask;

	@BeforeEach
	void setUp() throws Exception {
		trackingLocationRepo.deleteAll();
		trackingSessionRepo.deleteAll();
		notificationRepo.deleteAll();
		auditEventRepo.deleteAll();
		deliveryProofRepo.deleteAll();
		dispatchTaskRepo.deleteAll();
		allocationRepo.deleteAll();
		resourceOfferRepo.deleteAll();
		aidNeedRepo.deleteAll();
		partnerRepo.deleteAll();
		userRepo.deleteAll();

		admin = createUser("Track Admin", "track.admin@relieflink.org", Role.ADMIN, null);
		northCoord = createUser("North Coord", "track.north@relieflink.org", Role.COORDINATOR, "North Sector");
		southCoord = createUser("South Coord", "track.south@relieflink.org", Role.COORDINATOR, "South Sector");
		partnerOwner1 = createUser("Partner One", "track.partner1@relieflink.org", Role.PARTNER, null);
		partnerOwner2 = createUser("Partner Two", "track.partner2@relieflink.org", Role.PARTNER, null);
		volunteerA = createUser("Volunteer Alpha", "track.volA@relieflink.org", Role.VOLUNTEER, null);
		volunteerB = createUser("Volunteer Beta", "track.volB@relieflink.org", Role.VOLUNTEER, null);

		adminToken = login(admin.getEmail());
		northCoordToken = login(northCoord.getEmail());
		southCoordToken = login(southCoord.getEmail());
		partner1Token = login(partnerOwner1.getEmail());
		partner2Token = login(partnerOwner2.getEmail());
		volunteerAToken = login(volunteerA.getEmail());
		volunteerBToken = login(volunteerB.getEmail());

		PartnerOrganization org1 = createVerifiedPartner(partnerOwner1, "North Aid Org", "North Sector");
		createVerifiedPartner(partnerOwner2, "Other Aid Org", "South Sector");

		AidNeed need = new AidNeed();
		need.setCreatedBy(northCoord);
		need.setCategory("FOOD");
		need.setQuantity(new BigDecimal("20"));
		need.setUnit("KG");
		need.setUrgency(UrgencyLevel.HIGH);
		need.setArea("North Sector");
		need.setDeliveryLatitude(new BigDecimal("16.7100000"));
		need.setDeliveryLongitude(new BigDecimal("74.2500000"));
		need.setValidUntil(LocalDateTime.now().plusDays(5));
		need.setStatus(NeedStatus.OPEN);
		need = aidNeedRepo.save(need);

		ResourceOffer offer = new ResourceOffer();
		offer.setPartner(org1);
		offer.setResourceName("Rice Rations");
		offer.setCategory("FOOD");
		offer.setQuantity(new BigDecimal("50"));
		offer.setUnit("KG");
		offer.setArea("North Sector");
		offer.setPickupLatitude(new BigDecimal("16.7000000"));
		offer.setPickupLongitude(new BigDecimal("74.2400000"));
		offer.setAvailableFrom(LocalDateTime.now().minusHours(2));
		offer.setAvailableUntil(LocalDateTime.now().plusDays(7));
		offer.setStatus(OfferStatus.AVAILABLE);
		offer = resourceOfferRepo.save(offer);

		Allocation allocation = new Allocation();
		allocation.setNeed(need);
		allocation.setOffer(offer);
		allocation.setAllocatedQty(new BigDecimal("20"));
		allocation.setCreatedBy(northCoord);
		allocation.setStatus(AllocationStatus.DISPATCHED);
		allocation = allocationRepo.save(allocation);

		DispatchTask task = new DispatchTask();
		task.setAllocation(allocation);
		task.setVolunteer(volunteerA);
		task.setAssignedBy(northCoord);
		task.setAssignedAt(LocalDateTime.now().minusMinutes(10));
		task.setPlannedPickupAt(LocalDateTime.now().plusHours(1));
		task.setPlannedDeliveryAt(LocalDateTime.now().plusHours(4));
		task.setPlannedAt(task.getPlannedDeliveryAt());
		task.setStatus(DispatchStatus.ASSIGNED);
		northTask = dispatchTaskRepo.save(task);
	}

	@Test
	void fullTrackingLifecycle_startsOnAccept_tracksDistance_continuesPickup_stopsOnDelivery() throws Exception {
		// Before acceptance: tracking not started and updates rejected
		mockMvc.perform(get("/api/tracking/deliveries/" + northTask.getId())
				.header("Authorization", "Bearer " + volunteerAToken))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.trackingStatus").value("NOT_STARTED"))
			.andExpect(jsonPath("$.canTransmit").value(false));

		mockMvc.perform(post("/api/volunteer/tasks/" + northTask.getId() + "/tracking/location")
				.header("Authorization", "Bearer " + volunteerAToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content(locationJson(16.701, 74.241, 10.0, Instant.now(), "evt-pre")))
			.andExpect(status().isConflict());

		// Volunteer accepts -> tracking session created automatically
		mockMvc.perform(patch("/api/volunteer/tasks/" + northTask.getId() + "/accept")
				.header("Authorization", "Bearer " + volunteerAToken))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.status").value("ACCEPTED"))
			.andExpect(jsonPath("$.trackingStatus").value("WAITING_FOR_LOCATION"));

		List<TrackingSession> sessions = trackingSessionRepo.findHistoryByDispatchTaskId(northTask.getId());
		assertThat(sessions).hasSize(1);
		assertThat(sessions.get(0).getStatus()).isEqualTo(TrackingStatus.WAITING_FOR_LOCATION);

		// Submit first valid coordinate
		Instant t1 = Instant.now().minusSeconds(20);
		mockMvc.perform(post("/api/volunteer/tasks/" + northTask.getId() + "/tracking/location")
				.header("Authorization", "Bearer " + volunteerAToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content(locationJson(16.7010, 74.2410, 12.0, t1, "evt-1")))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.trackingStatus").value("ACTIVE"))
			.andExpect(jsonPath("$.signalFreshness").value("LIVE"))
			.andExpect(jsonPath("$.latitude").value(16.7010));

		// Duplicate clientEventId is idempotent and does not duplicate point
		mockMvc.perform(post("/api/volunteer/tasks/" + northTask.getId() + "/tracking/location")
				.header("Authorization", "Bearer " + volunteerAToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content(locationJson(16.7010, 74.2410, 12.0, t1, "evt-1")))
			.andExpect(status().isOk());
		assertThat(trackingLocationRepo.countByTrackingSessionId(sessions.get(0).getId())).isEqualTo(1L);

		// Submit moved coordinate (~550m northeast) -> accumulates distance
		Instant t2 = Instant.now().minusSeconds(5);
		MvcResult movedRes = mockMvc.perform(post("/api/volunteer/tasks/" + northTask.getId() + "/tracking/location")
				.header("Authorization", "Bearer " + volunteerAToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content(locationJson(16.7050, 74.2440, 10.0, t2, "evt-2")))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.trackingStatus").value("ACTIVE"))
			.andReturn();
		double totalDistance = objectMapper.readTree(movedRes.getResponse().getContentAsString())
			.get("totalDistanceMeters").asDouble();
		assertThat(totalDistance).isBetween(450.0, 650.0);

		// Out-of-order older point does not overwrite latest coordinate or inflate distance
		mockMvc.perform(post("/api/volunteer/tasks/" + northTask.getId() + "/tracking/location")
				.header("Authorization", "Bearer " + volunteerAToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content(locationJson(16.6990, 74.2390, 10.0, t1.minusSeconds(10), "evt-old")))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.latitude").value(16.7050));

		// Confirm pickup -> tracking continues cleanly in the same session
		mockMvc.perform(patch("/api/volunteer/tasks/" + northTask.getId() + "/pickup")
				.header("Authorization", "Bearer " + volunteerAToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"remarks\":\"Loaded at partner depot\"}"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.status").value("PICKED_UP"));

		assertThat(trackingSessionRepo.findHistoryByDispatchTaskId(northTask.getId())).hasSize(1);

		// Confirm physical delivery -> tracking stops immediately (COMPLETED)
		mockMvc.perform(patch("/api/volunteer/tasks/" + northTask.getId() + "/deliver")
				.header("Authorization", "Bearer " + volunteerAToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"deliveredQty\":20,\"remarks\":\"Handed to community center\"}"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.status").value("DELIVERED"));

		TrackingSession completed = trackingSessionRepo.findHistoryByDispatchTaskId(northTask.getId()).get(0);
		assertThat(completed.getStatus()).isEqualTo(TrackingStatus.COMPLETED);
		assertThat(completed.getActiveDispatchTaskId()).isNull();
		assertThat(completed.getEndedAt()).isNotNull();

		// Subsequent updates after physical delivery are rejected
		mockMvc.perform(post("/api/volunteer/tasks/" + northTask.getId() + "/tracking/location")
				.header("Authorization", "Bearer " + volunteerAToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content(locationJson(16.7090, 74.2490, 10.0, Instant.now(), "evt-after-deliver")))
			.andExpect(status().isConflict());
	}

	@Test
	void authorizationAndPrivacyRules_enforcedOnRestAndWebSocket() throws Exception {
		mockMvc.perform(patch("/api/volunteer/tasks/" + northTask.getId() + "/accept")
				.header("Authorization", "Bearer " + volunteerAToken))
			.andExpect(status().isOk());

		mockMvc.perform(post("/api/volunteer/tasks/" + northTask.getId() + "/tracking/location")
				.header("Authorization", "Bearer " + volunteerAToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content(locationJson(16.702, 74.242, 10.0, Instant.now(), "evt-auth-1")))
			.andExpect(status().isOk());

		// Another volunteer cannot submit GPS updates -> 403
		mockMvc.perform(post("/api/volunteer/tasks/" + northTask.getId() + "/tracking/location")
				.header("Authorization", "Bearer " + volunteerBToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content(locationJson(16.703, 74.243, 10.0, Instant.now(), "evt-volB")))
			.andExpect(status().isForbidden());

		// Admin/Coordinator/Partner cannot submit volunteer GPS -> 403
		for (String nonVolToken : List.of(adminToken, northCoordToken, partner1Token)) {
			mockMvc.perform(post("/api/volunteer/tasks/" + northTask.getId() + "/tracking/location")
					.header("Authorization", "Bearer " + nonVolToken)
					.contentType(MediaType.APPLICATION_JSON)
					.content(locationJson(16.703, 74.243, 10.0, Instant.now(), "evt-role")))
				.andExpect(status().isForbidden());
		}

		// Contributing partner, north coordinator, and admin see precise coordinates
		for (String allowedToken : List.of(adminToken, northCoordToken, partner1Token, volunteerAToken)) {
			mockMvc.perform(get("/api/tracking/deliveries/" + northTask.getId())
					.header("Authorization", "Bearer " + allowedToken))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.authorizedForPreciseTracking").value(true))
				.andExpect(jsonPath("$.latitude").value(16.702));

			mockMvc.perform(get("/api/tracking/deliveries/" + northTask.getId() + "/location")
					.header("Authorization", "Bearer " + allowedToken))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.latitude").value(16.702));
		}

		// Unrelated partner, out-of-area coordinator, and unrelated volunteer see overview only without coords
		for (String restrictedToken : List.of(partner2Token, southCoordToken, volunteerBToken)) {
			mockMvc.perform(get("/api/tracking/deliveries/" + northTask.getId())
					.header("Authorization", "Bearer " + restrictedToken))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.authorizedForPreciseTracking").value(false))
				.andExpect(jsonPath("$.latitude").doesNotExist())
				.andExpect(jsonPath("$.volunteerName").doesNotExist());

			mockMvc.perform(get("/api/tracking/deliveries/" + northTask.getId() + "/location")
					.header("Authorization", "Bearer " + restrictedToken))
				.andExpect(status().isForbidden());

			mockMvc.perform(get("/api/tracking/deliveries/" + northTask.getId() + "/history")
					.header("Authorization", "Bearer " + restrictedToken))
				.andExpect(status().isForbidden());
		}

		// WebSocket channel interceptor rejects unauthenticated CONNECT and unauthorized SUBSCRIBE
		StompHeaderAccessor unauthConnect = StompHeaderAccessor.create(StompCommand.CONNECT);
		Message<byte[]> unauthMsg = MessageBuilder.createMessage(new byte[0], unauthConnect.getMessageHeaders());
		assertThatThrownBy(() -> trackingChannelInterceptor.preSend(unauthMsg, null))
			.isInstanceOf(AccessDeniedException.class);

		StompHeaderAccessor p2Connect = StompHeaderAccessor.create(StompCommand.CONNECT);
		p2Connect.addNativeHeader("Authorization", "Bearer " + partner2Token);
		p2Connect.setLeaveMutable(true);
		Message<?> connectedP2 = trackingChannelInterceptor.preSend(
			MessageBuilder.createMessage(new byte[0], p2Connect.getMessageHeaders()), null
		);
		StompHeaderAccessor p2ConnAccessor = StompHeaderAccessor.wrap(connectedP2);

		StompHeaderAccessor p2Sub = StompHeaderAccessor.create(StompCommand.SUBSCRIBE);
		p2Sub.setUser(p2ConnAccessor.getUser());
		p2Sub.setDestination("/user/queue/tracking/" + northTask.getId());
		assertThatThrownBy(() -> trackingChannelInterceptor.preSend(
			MessageBuilder.createMessage(new byte[0], p2Sub.getMessageHeaders()), null
		)).isInstanceOf(AccessDeniedException.class);
	}

	@Test
	void validationPauseResumeAndReassignment_behaveSafely() throws Exception {
		mockMvc.perform(patch("/api/volunteer/tasks/" + northTask.getId() + "/accept")
				.header("Authorization", "Bearer " + volunteerAToken))
			.andExpect(status().isOk());

		// Invalid coordinates & negative accuracy -> 400
		mockMvc.perform(post("/api/volunteer/tasks/" + northTask.getId() + "/tracking/location")
				.header("Authorization", "Bearer " + volunteerAToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content(locationJson(95.0, 74.24, 10.0, Instant.now(), "evt-bad-lat")))
			.andExpect(status().isBadRequest());
		mockMvc.perform(post("/api/volunteer/tasks/" + northTask.getId() + "/tracking/location")
				.header("Authorization", "Bearer " + volunteerAToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content(locationJson(16.70, 74.24, -5.0, Instant.now(), "evt-bad-acc")))
			.andExpect(status().isBadRequest());

		// Pause -> updates rejected; Resume -> updates accepted
		mockMvc.perform(post("/api/volunteer/tasks/" + northTask.getId() + "/tracking/pause")
				.header("Authorization", "Bearer " + volunteerAToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"reason\":\"Privacy break\"}"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.trackingStatus").value("PAUSED"));

		mockMvc.perform(post("/api/volunteer/tasks/" + northTask.getId() + "/tracking/location")
				.header("Authorization", "Bearer " + volunteerAToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content(locationJson(16.702, 74.242, 10.0, Instant.now(), "evt-while-paused")))
			.andExpect(status().isConflict());

		mockMvc.perform(post("/api/volunteer/tasks/" + northTask.getId() + "/tracking/resume")
				.header("Authorization", "Bearer " + volunteerAToken))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.trackingStatus").value("WAITING_FOR_LOCATION"));

		mockMvc.perform(post("/api/volunteer/tasks/" + northTask.getId() + "/tracking/location")
				.header("Authorization", "Bearer " + volunteerAToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content(locationJson(16.702, 74.242, 10.0, Instant.now(), "evt-resumed")))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.trackingStatus").value("ACTIVE"));

		// Reassign to Volunteer B -> closes Volunteer A session, Volunteer A blocked, Volunteer B creates new session on accept
		mockMvc.perform(patch("/api/coordinator/dispatch/" + northTask.getId() + "/reassign")
				.header("Authorization", "Bearer " + northCoordToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content(objectMapper.writeValueAsString(Map.of(
					"volunteerId", volunteerB.getId(),
					"reason", "Volunteer A vehicle issue"
				))))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.status").value("ASSIGNED"));

		mockMvc.perform(post("/api/volunteer/tasks/" + northTask.getId() + "/tracking/location")
				.header("Authorization", "Bearer " + volunteerAToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content(locationJson(16.703, 74.243, 10.0, Instant.now(), "evt-prev-vol")))
			.andExpect(status().isForbidden());

		mockMvc.perform(patch("/api/volunteer/tasks/" + northTask.getId() + "/accept")
				.header("Authorization", "Bearer " + volunteerBToken))
			.andExpect(status().isOk());

		List<TrackingSession> historySessions = trackingSessionRepo.findHistoryByDispatchTaskId(northTask.getId());
		assertThat(historySessions).hasSize(2);
		assertThat(historySessions.get(0).getVolunteer().getId()).isEqualTo(volunteerB.getId());
		assertThat(historySessions.get(1).getStatus()).isEqualTo(TrackingStatus.CANCELLED);
	}

	private String locationJson(double lat, double lon, double accuracy, Instant recordedAt, String eventId)
			throws Exception {
		return objectMapper.writeValueAsString(Map.of(
			"latitude", lat,
			"longitude", lon,
			"accuracy", accuracy,
			"recordedAt", recordedAt.toString(),
			"clientEventId", eventId,
			"sequenceNumber", 1
		));
	}

	private User createUser(String name, String email, Role role, String area) {
		User user = new User();
		user.setName(name);
		user.setEmail(email);
		user.setPasswordHash(passwordEncoder.encode("StrongPass123!"));
		user.setRole(role);
		user.setActive(true);
		if (role == Role.COORDINATOR) {
			user.setApprovalStatus(CoordinatorApprovalStatus.APPROVED);
			user.setAssignedAreas(area);
		}
		return userRepo.save(user);
	}

	private PartnerOrganization createVerifiedPartner(User owner, String name, String area) {
		PartnerOrganization org = new PartnerOrganization();
		org.setUser(owner);
		org.setName(name);
		org.setType("NGO");
		org.setContactPerson(owner.getName());
		org.setContactNumber("9876543210");
		org.setServiceArea(area);
		org.setVerificationStatus(VerificationStatus.VERIFIED);
		return partnerRepo.save(org);
	}

	private String login(String email) throws Exception {
		String payload = objectMapper.writeValueAsString(Map.of(
			"email", email,
			"password", "StrongPass123!"
		));
		MvcResult res = mockMvc.perform(post("/api/auth/login")
				.contentType(MediaType.APPLICATION_JSON)
				.content(payload))
			.andExpect(status().isOk())
			.andReturn();
		JsonNode node = objectMapper.readTree(res.getResponse().getContentAsString());
		return node.get("token").asText();
	}
}
