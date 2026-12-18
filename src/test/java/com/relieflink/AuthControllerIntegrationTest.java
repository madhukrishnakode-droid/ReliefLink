package com.relieflink;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.Map;

import javax.crypto.SecretKey;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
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
import com.relieflink.security.JwtService;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AuthControllerIntegrationTest {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private UserRepo userRepo;

	@Autowired
	private PartnerRepo partnerRepo;

	@Autowired
	private AuditEventRepo auditEventRepo;

	@Autowired
	private NotificationRepo notificationRepo;

	@Autowired
	private DeliveryProofRepo deliveryProofRepo;

	@Autowired
	private DispatchTaskRepo dispatchTaskRepo;

	@Autowired
	private AllocationRepo allocationRepo;

	@Autowired
	private AidNeedRepo aidNeedRepo;

	@Autowired
	private ResourceOfferRepo resourceOfferRepo;

	@Autowired
	private PasswordEncoder passwordEncoder;

	@Autowired
	private JwtService jwtService;

	@Value("${app.jwt.secret}")
	private String jwtSecret;

	private final ObjectMapper objectMapper = new ObjectMapper();

	@BeforeEach
	void cleanTestUsers() {
		notificationRepo.deleteAllInBatch();
		deliveryProofRepo.deleteAll();
		dispatchTaskRepo.deleteAll();
		allocationRepo.deleteAll();
		aidNeedRepo.deleteAll();
		resourceOfferRepo.deleteAll();
		auditEventRepo.deleteAll();
		partnerRepo.deleteAll();
		userRepo.deleteAll();
	}

	@Test
	void registerPartnerSucceedsAndStoresBcryptHash() throws Exception {
		String payload = objectMapper.writeValueAsString(Map.of(
			"name", "Hope Aid Partner",
			"email", "  Partner.One@Example.COM ",
			"password", "StrongPass123!",
			"role", "PARTNER"
		));

		mockMvc.perform(post("/api/auth/register")
				.contentType(MediaType.APPLICATION_JSON)
				.content(payload))
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.name").value("Hope Aid Partner"))
			.andExpect(jsonPath("$.email").value("partner.one@example.com"))
			.andExpect(jsonPath("$.role").value("PARTNER"))
			.andExpect(jsonPath("$.passwordHash").doesNotExist());

		User saved = userRepo.findByEmail("partner.one@example.com").orElseThrow();
		assertThat(saved.getPasswordHash()).isNotEqualTo("StrongPass123!");
		assertThat(passwordEncoder.matches("StrongPass123!", saved.getPasswordHash())).isTrue();
		assertThat(partnerRepo.count()).isZero();
	}

	@Test
	void registerVolunteerSucceeds() throws Exception {
		String payload = objectMapper.writeValueAsString(Map.of(
			"name", "Field Volunteer",
			"email", "volunteer@example.org",
			"password", "VolunteerPass1!",
			"role", "VOLUNTEER"
		));

		mockMvc.perform(post("/api/auth/register")
				.contentType(MediaType.APPLICATION_JSON)
				.content(payload))
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.role").value("VOLUNTEER"))
			.andExpect(jsonPath("$.email").value("volunteer@example.org"));
	}

	@Test
	void registerDuplicateEmailReturnsConflict() throws Exception {
		createUser("Existing Partner", "dup@example.org", "StrongPass123!", Role.PARTNER);

		String payload = objectMapper.writeValueAsString(Map.of(
			"name", "Duplicate User",
			"email", "DUP@EXAMPLE.ORG",
			"password", "StrongPass123!",
			"role", "VOLUNTEER"
		));

		mockMvc.perform(post("/api/auth/register")
				.contentType(MediaType.APPLICATION_JSON)
				.content(payload))
			.andExpect(status().isConflict())
			.andExpect(jsonPath("$.status").value(409));
	}

	@Test
	void registerInvalidEmailEmptyFieldsWeakAndOverlongPasswordReturnBadRequest() throws Exception {
		String invalidEmail = objectMapper.writeValueAsString(Map.of(
			"name", "User",
			"email", "not-an-email",
			"password", "StrongPass123!",
			"role", "VOLUNTEER"
		));
		mockMvc.perform(post("/api/auth/register")
				.contentType(MediaType.APPLICATION_JSON)
				.content(invalidEmail))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.fieldErrors.email").exists());

		String emptyFields = objectMapper.writeValueAsString(Map.of(
			"name", "",
			"email", "",
			"password", "",
			"role", ""
		));
		mockMvc.perform(post("/api/auth/register")
				.contentType(MediaType.APPLICATION_JSON)
				.content(emptyFields))
			.andExpect(status().isBadRequest());

		String weakPassword = objectMapper.writeValueAsString(Map.of(
			"name", "User",
			"email", "weak@example.org",
			"password", "short",
			"role", "VOLUNTEER"
		));
		mockMvc.perform(post("/api/auth/register")
				.contentType(MediaType.APPLICATION_JSON)
				.content(weakPassword))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.fieldErrors.password").exists());

		String overLimitPassword = objectMapper.writeValueAsString(Map.of(
			"name", "User",
			"email", "longpass@example.org",
			"password", "a".repeat(73),
			"role", "VOLUNTEER"
		));
		mockMvc.perform(post("/api/auth/register")
				.contentType(MediaType.APPLICATION_JSON)
				.content(overLimitPassword))
			.andExpect(status().isBadRequest());
	}

	@Test
	void registerInvalidRoleReturnsBadRequestAdminReturnsForbiddenAndCoordinatorRequiresAreaAsPending() throws Exception {
		String invalidRole = objectMapper.writeValueAsString(Map.of(
			"name", "Invalid Role Attempt",
			"email", "invalidrole@example.org",
			"password", "StrongPass123!",
			"role", "SUPER_ADMIN"
		));
		mockMvc.perform(post("/api/auth/register")
				.contentType(MediaType.APPLICATION_JSON)
				.content(invalidRole))
			.andExpect(status().isBadRequest());

		String adminAttempt = objectMapper.writeValueAsString(Map.of(
			"name", "Admin Attempt",
			"email", "admin@example.org",
			"password", "StrongPass123!",
			"role", "ADMIN"
		));
		mockMvc.perform(post("/api/auth/register")
				.contentType(MediaType.APPLICATION_JSON)
				.content(adminAttempt))
			.andExpect(status().isForbidden())
			.andExpect(jsonPath("$.status").value(403));

		assertThat(userRepo.existsByEmail("admin@example.org")).isFalse();

		String coordinatorWithoutArea = objectMapper.writeValueAsString(Map.of(
			"name", "Coord Without Area",
			"email", "coord.noarea@example.org",
			"password", "StrongPass123!",
			"role", "COORDINATOR"
		));
		mockMvc.perform(post("/api/auth/register")
				.contentType(MediaType.APPLICATION_JSON)
				.content(coordinatorWithoutArea))
			.andExpect(status().isBadRequest());

		String coordinatorWithArea = objectMapper.writeValueAsString(Map.of(
			"name", "Pending Field Coordinator",
			"email", "coord.public@example.org",
			"password", "StrongPass123!",
			"role", "COORDINATOR",
			"preferredServiceArea", "Coastal Sector"
		));
		mockMvc.perform(post("/api/auth/register")
				.contentType(MediaType.APPLICATION_JSON)
				.content(coordinatorWithArea))
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.role").value("COORDINATOR"))
			.andExpect(jsonPath("$.approvalStatus").value("PENDING"))
			.andExpect(jsonPath("$.preferredServiceArea").value("Coastal Sector"))
			.andExpect(jsonPath("$.assignedAreas").isEmpty());

		User savedCoord = userRepo.findByEmail("coord.public@example.org").orElseThrow();
		assertThat(savedCoord.isActive()).isTrue();
		assertThat(savedCoord.getAssignedAreaList()).isEmpty();
	}

	@Test
	void loginSucceedsForAllThreeRolesAndReturnsJwt() throws Exception {
		createUser("Coord User", "coord@relieflink.org", "CoordPass123!", Role.COORDINATOR);
		createUser("Partner User", "partner@relieflink.org", "PartnerPass123!", Role.PARTNER);
		createUser("Volunteer User", "volunteer@relieflink.org", "VolunteerPass123!", Role.VOLUNTEER);

		String coordToken = performLoginAndExtractToken("COORD@RELIEFLINK.ORG", "CoordPass123!", "COORDINATOR");
		String partnerToken = performLoginAndExtractToken("partner@relieflink.org", "PartnerPass123!", "PARTNER");
		String volunteerToken = performLoginAndExtractToken("volunteer@relieflink.org", "VolunteerPass123!", "VOLUNTEER");

		assertThat(jwtService.extractUsername(coordToken)).isEqualTo("coord@relieflink.org");
		assertThat(jwtService.extractUsername(partnerToken)).isEqualTo("partner@relieflink.org");
		assertThat(jwtService.extractUsername(volunteerToken)).isEqualTo("volunteer@relieflink.org");
	}

	@Test
	void loginFailuresReturnUnauthorizedOrBadRequestWithGenericMessage() throws Exception {
		createUser("Partner User", "partner@relieflink.org", "PartnerPass123!", Role.PARTNER);

		String wrongPassword = objectMapper.writeValueAsString(Map.of(
			"email", "partner@relieflink.org",
			"password", "WrongPassword1!"
		));
		MvcResult wrongPwdResult = mockMvc.perform(post("/api/auth/login")
				.contentType(MediaType.APPLICATION_JSON)
				.content(wrongPassword))
			.andExpect(status().isUnauthorized())
			.andReturn();

		String unknownEmail = objectMapper.writeValueAsString(Map.of(
			"email", "missing@relieflink.org",
			"password", "WrongPassword1!"
		));
		MvcResult unknownEmailResult = mockMvc.perform(post("/api/auth/login")
				.contentType(MediaType.APPLICATION_JSON)
				.content(unknownEmail))
			.andExpect(status().isUnauthorized())
			.andReturn();

		String msg1 = objectMapper.readTree(wrongPwdResult.getResponse().getContentAsString()).get("message").asText();
		String msg2 = objectMapper.readTree(unknownEmailResult.getResponse().getContentAsString()).get("message").asText();
		assertThat(msg1).isEqualTo(msg2);

		String invalidRequest = objectMapper.writeValueAsString(Map.of(
			"email", "invalid",
			"password", ""
		));
		mockMvc.perform(post("/api/auth/login")
				.contentType(MediaType.APPLICATION_JSON)
				.content(invalidRequest))
			.andExpect(status().isBadRequest());
	}

	@Test
	void jwtValidationHandlesValidMissingInvalidExpiredAndTamperedTokens() throws Exception {
		createUser("Volunteer User", "jwt.user@relieflink.org", "VolunteerPass123!", Role.VOLUNTEER);
		String validToken = performLoginAndExtractToken("jwt.user@relieflink.org", "VolunteerPass123!", "VOLUNTEER");

		// Valid token -> /api/auth/me returns only authenticated user's info
		mockMvc.perform(get("/api/auth/me")
				.header("Authorization", "Bearer " + validToken))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.email").value("jwt.user@relieflink.org"))
			.andExpect(jsonPath("$.role").value("VOLUNTEER"))
			.andExpect(jsonPath("$.passwordHash").doesNotExist());

		// Missing token
		mockMvc.perform(get("/api/auth/me"))
			.andExpect(status().isUnauthorized());

		// Invalid token format
		mockMvc.perform(get("/api/auth/me")
				.header("Authorization", "Bearer invalid.jwt.token"))
			.andExpect(status().isUnauthorized());

		// Tampered signature
		String tampered = validToken.substring(0, validToken.length() - 2) + "aa";
		mockMvc.perform(get("/api/auth/me")
				.header("Authorization", "Bearer " + tampered))
			.andExpect(status().isUnauthorized());

		// Expired token
		String expiredToken = buildExpiredToken("jwt.user@relieflink.org");
		mockMvc.perform(get("/api/auth/me")
				.header("Authorization", "Bearer " + expiredToken))
			.andExpect(status().isUnauthorized());
	}

	@Test
	void roleBasedAuthorizationEnforcesCoordinatorPartnerAndVolunteerAccess() throws Exception {
		createUser("Coord User", "coord.authz@relieflink.org", "CoordPass123!", Role.COORDINATOR);
		createUser("Partner User", "partner.authz@relieflink.org", "PartnerPass123!", Role.PARTNER);
		createUser("Volunteer User", "volunteer.authz@relieflink.org", "VolunteerPass123!", Role.VOLUNTEER);

		String coordToken = performLoginAndExtractToken("coord.authz@relieflink.org", "CoordPass123!", "COORDINATOR");
		String partnerToken = performLoginAndExtractToken("partner.authz@relieflink.org", "PartnerPass123!", "PARTNER");
		String volunteerToken = performLoginAndExtractToken("volunteer.authz@relieflink.org", "VolunteerPass123!", "VOLUNTEER");

		// Authorized role access
		mockMvc.perform(get("/api/coordinator/access").header("Authorization", "Bearer " + coordToken))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.role").value("COORDINATOR"));

		mockMvc.perform(get("/api/partner/access").header("Authorization", "Bearer " + partnerToken))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.role").value("PARTNER"));

		mockMvc.perform(get("/api/volunteer/access").header("Authorization", "Bearer " + volunteerToken))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.role").value("VOLUNTEER"));

		// Cross-role denial -> 403
		mockMvc.perform(get("/api/coordinator/access").header("Authorization", "Bearer " + partnerToken))
			.andExpect(status().isForbidden());

		mockMvc.perform(get("/api/partner/access").header("Authorization", "Bearer " + volunteerToken))
			.andExpect(status().isForbidden());

		// Unauthenticated access -> 401
		mockMvc.perform(get("/api/coordinator/access")).andExpect(status().isUnauthorized());
		mockMvc.perform(get("/api/partner/access")).andExpect(status().isUnauthorized());
		mockMvc.perform(get("/api/volunteer/access")).andExpect(status().isUnauthorized());
	}

	private User createUser(String name, String email, String rawPassword, Role role) {
		User user = new User();
		user.setName(name);
		user.setEmail(email);
		user.setPasswordHash(passwordEncoder.encode(rawPassword));
		user.setRole(role);
		return userRepo.save(user);
	}

	private String performLoginAndExtractToken(String email, String password, String expectedRole) throws Exception {
		String loginPayload = objectMapper.writeValueAsString(Map.of(
			"email", email,
			"password", password
		));

		MvcResult result = mockMvc.perform(post("/api/auth/login")
				.contentType(MediaType.APPLICATION_JSON)
				.content(loginPayload))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.token").isNotEmpty())
			.andExpect(jsonPath("$.tokenType").value("Bearer"))
			.andExpect(jsonPath("$.expiresIn").isNumber())
			.andExpect(jsonPath("$.userId").isNumber())
			.andExpect(jsonPath("$.role").value(expectedRole))
			.andExpect(jsonPath("$.passwordHash").doesNotExist())
			.andReturn();

		JsonNode json = objectMapper.readTree(result.getResponse().getContentAsString());
		return json.get("token").asText();
	}

	private String buildExpiredToken(String subject) {
		byte[] keyBytes;
		try {
			keyBytes = Decoders.BASE64.decode(jwtSecret);
		} catch (RuntimeException ex) {
			keyBytes = jwtSecret.getBytes(StandardCharsets.UTF_8);
		}
		if (keyBytes.length < 32) {
			keyBytes = jwtSecret.getBytes(StandardCharsets.UTF_8);
		}
		SecretKey key = Keys.hmacShaKeyFor(keyBytes);
		Date now = new Date();
		return Jwts.builder()
			.subject(subject)
			.issuedAt(new Date(now.getTime() - 120_000))
			.expiration(new Date(now.getTime() - 60_000))
			.signWith(key)
			.compact();
	}
}
