package com.sample.reliefLink;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sample.reliefLink.audit.repository.AuditEventRepository;
import com.sample.reliefLink.auth.AppUser;
import com.sample.reliefLink.auth.AppUserRepository;
import com.sample.reliefLink.partner.enums.VerificationStatus;
import com.sample.reliefLink.partner.repository.PartnerRepository;
import com.sample.reliefLink.partner.repository.PartnerVerificationHistoryRepository;
import com.sample.reliefLink.request.repository.ResourceDonationRepository;
import com.sample.reliefLink.request.repository.ResourceRequestRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class PartnerIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private PartnerRepository partnerRepository;
    @Autowired private PartnerVerificationHistoryRepository historyRepository;
    @Autowired private AppUserRepository appUserRepository;
    @Autowired private AuditEventRepository auditEventRepository;
    @Autowired private ResourceDonationRepository donationRepository;
    @Autowired private ResourceRequestRepository requestRepository;

    @BeforeEach
    void cleanPartnerData() {
        auditEventRepository.deleteAll();
        donationRepository.deleteAll();
        requestRepository.deleteAll();
        historyRepository.deleteAll();
        appUserRepository.findAll().stream()
                .filter(u -> u.getPartnerId() != null)
                .forEach(appUserRepository::delete);
        partnerRepository.deleteAll();
    }

    @Test
    void partnerRegistrationVerificationProfileUpdateAndResubmitFlow() throws Exception {
        String regPayload = """
            {
              "name": "Mercy Aid Network",
              "type": "NGO",
              "contactPerson": "Priya Menon",
              "phone": "9876543210",
              "serviceArea": "Kochi South",
              "email": "priya@mercyaid.org",
              "password": "StrongPassword123"
            }
            """;

        MvcResult regResult = mockMvc.perform(post("/api/partners")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(regPayload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.verificationStatus").value("PENDING"))
                .andExpect(jsonPath("$.email").value("priya@mercyaid.org"))
                .andExpect(jsonPath("$.password").doesNotExist())
                .andReturn();

        Long partnerId = objectMapper.readTree(regResult.getResponse().getContentAsString()).get("id").asLong();

        AppUser user = appUserRepository.findByEmailIgnoreCase("priya@mercyaid.org").orElseThrow();
        assertThat(user.getPasswordHash()).isNotEqualTo("StrongPassword123");
        assertThat(user.getPasswordHash()).startsWith("$2");

        // Duplicate email rejected with 409
        mockMvc.perform(post("/api/partners")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(regPayload))
                .andExpect(status().isConflict());

        // Login as partner
        String partnerToken = login("priya@mercyaid.org", "StrongPassword123");
        String reviewerToken = login("reviewer@relieflink.org", "Reviewer@1234");

        // Partner cannot verify themselves (403)
        mockMvc.perform(patch("/api/partners/" + partnerId + "/verification")
                        .header("Authorization", "Bearer " + partnerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"verificationStatus\":\"VERIFIED\"}"))
                .andExpect(status().isForbidden());

        // Rejection without reason returns 400
        mockMvc.perform(patch("/api/partners/" + partnerId + "/verification")
                        .header("Authorization", "Bearer " + reviewerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"verificationStatus\":\"REJECTED\",\"reason\":\"\"}"))
                .andExpect(status().isBadRequest());

        // Reviewer rejects with reason
        mockMvc.perform(patch("/api/partners/" + partnerId + "/verification")
                        .header("Authorization", "Bearer " + reviewerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"verificationStatus\":\"REJECTED\",\"reason\":\"Missing registration certificate\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.verificationStatus").value("REJECTED"))
                .andExpect(jsonPath("$.rejectionReason").value("Missing registration certificate"));

        // Partner updates profile and resubmits
        mockMvc.perform(patch("/api/partners/me")
                        .header("Authorization", "Bearer " + partnerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"registrationNumber\":\"NGO-2026-99\",\"phone\":\"9876543219\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.registrationNumber").value("NGO-2026-99"));

        // Attempting to change verification status via PATCH /me does not alter status
        mockMvc.perform(patch("/api/partners/me")
                        .header("Authorization", "Bearer " + partnerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"serviceArea\":\"Kochi Central\",\"verificationStatus\":\"VERIFIED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.verificationStatus").value("REJECTED"));

        mockMvc.perform(post("/api/partners/me/resubmit")
                        .header("Authorization", "Bearer " + partnerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.verificationStatus").value("PENDING"));

        // Reviewer verifies resubmitted partner
        mockMvc.perform(patch("/api/partners/" + partnerId + "/verification")
                        .header("Authorization", "Bearer " + reviewerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"verificationStatus\":\"VERIFIED\",\"reason\":\"Documents validated\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.verificationStatus").value("VERIFIED"))
                .andExpect(jsonPath("$.verificationHistory.length()").value(3));

        // Invalid phone update returns 400 with fieldErrors
        mockMvc.perform(patch("/api/partners/me")
                        .header("Authorization", "Bearer " + partnerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"phone\":\"123\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.phone").exists());

        // Changing legal name on VERIFIED partner triggers re-verification
        mockMvc.perform(patch("/api/partners/me")
                        .header("Authorization", "Bearer " + partnerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Mercy Aid Global\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.verificationStatus").value("PENDING"));

        assertThat(historyRepository.findByPartner_IdOrderByReviewedAtDesc(partnerId)).hasSize(4);
        assertThat(partnerRepository.findById(partnerId).orElseThrow().getVerificationStatus())
                .isEqualTo(VerificationStatus.PENDING);
    }

    @Test
    void invalidRegistrationDataReturnsFieldValidationErrors() throws Exception {
        String invalidPayload = """
            {
              "name": "",
              "type": "INVALID_TYPE",
              "contactPerson": "A",
              "phone": "12345",
              "serviceArea": "",
              "email": "not-an-email",
              "password": "123"
            }
            """;

        mockMvc.perform(post("/api/partners")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidPayload))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.fieldErrors.name").exists())
                .andExpect(jsonPath("$.fieldErrors.type").exists())
                .andExpect(jsonPath("$.fieldErrors.phone").exists())
                .andExpect(jsonPath("$.fieldErrors.email").exists())
                .andExpect(jsonPath("$.fieldErrors.password").exists());
    }

    private String login(String email, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode node = objectMapper.readTree(result.getResponse().getContentAsString());
        return node.get("accessToken").asText();
    }
}
