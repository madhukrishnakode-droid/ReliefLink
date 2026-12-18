package com.sample.reliefLink;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sample.reliefLink.audit.repository.AuditEventRepository;
import com.sample.reliefLink.auth.AppUserRepository;
import com.sample.reliefLink.offer.repository.ResourceOfferRepository;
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
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ResourceRequestIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private ResourceDonationRepository donationRepository;
    @Autowired private ResourceRequestRepository requestRepository;
    @Autowired private ResourceOfferRepository offerRepository;
    @Autowired private PartnerVerificationHistoryRepository historyRepository;
    @Autowired private PartnerRepository partnerRepository;
    @Autowired private AppUserRepository appUserRepository;
    @Autowired private AuditEventRepository auditEventRepository;

    @BeforeEach
    void clean() {
        auditEventRepository.deleteAll();
        donationRepository.deleteAll();
        requestRepository.deleteAll();
        offerRepository.deleteAll();
        historyRepository.deleteAll();
        appUserRepository.findAll().stream()
                .filter(u -> u.getPartnerId() != null)
                .forEach(appUserRepository::delete);
        partnerRepository.deleteAll();
    }

    @Test
    void certificateUploadDisasterRequestDonationAutoReductionAndProofFlow() throws Exception {
        String regJson = """
            {
              "name": "Kerala Care Trust",
              "type": "NGO",
              "contactPerson": "Meera Nair",
              "phone": "9876543210",
              "serviceArea": "Wayanad",
              "email": "meera@keralacare.org",
              "password": "Password123!",
              "certificateNumber": "DARPAN-KL-2026-441"
            }
            """;

        MockMultipartFile dataPart = new MockMultipartFile(
                "data", "", MediaType.APPLICATION_JSON_VALUE, regJson.getBytes(StandardCharsets.UTF_8));
        MockMultipartFile certFile = new MockMultipartFile(
                "certificate", "ngo-cert.pdf", MediaType.APPLICATION_PDF_VALUE, "%PDF-1.4 sample".getBytes(StandardCharsets.UTF_8));

        MvcResult regRes = mockMvc.perform(multipart("/api/partners")
                        .file(dataPart)
                        .file(certFile))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.certificateNumber").value("DARPAN-KL-2026-441"))
                .andExpect(jsonPath("$.hasCertificate").value(true))
                .andExpect(jsonPath("$.certificateFileName").value("ngo-cert.pdf"))
                .andReturn();

        Long partnerId = objectMapper.readTree(regRes.getResponse().getContentAsString()).get("id").asLong();
        String reviewerToken = login("reviewer@relieflink.org", "Reviewer@1234");
        String coordinatorToken = login("coordinator@relieflink.org", "Coordinator@1234");
        String partnerToken = login("meera@keralacare.org", "Password123!");

        // Reviewer can download uploaded certificate
        mockMvc.perform(get("/api/partners/" + partnerId + "/certificate")
                        .header("Authorization", "Bearer " + reviewerToken))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_PDF));

        // Verify partner
        mockMvc.perform(patch("/api/partners/" + partnerId + "/verification")
                        .header("Authorization", "Bearer " + reviewerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"verificationStatus\":\"VERIFIED\"}"))
                .andExpect(status().isOk());

        // Partner creates an offer of 200 kg FOOD
        String start = LocalDateTime.now().minusHours(1).format(DateTimeFormatter.ISO_LOCAL_DATE_TIME);
        String end = LocalDateTime.now().plusDays(5).format(DateTimeFormatter.ISO_LOCAL_DATE_TIME);
        MvcResult offerRes = mockMvc.perform(post("/api/offers")
                        .header("Authorization", "Bearer " + partnerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {
                              "category": "FOOD",
                              "title": "Rice Bags",
                              "quantity": 200,
                              "unit": "kg",
                              "area": "Wayanad",
                              "availableFrom": "%s",
                              "availableUntil": "%s"
                            }
                            """.formatted(start, end)))
                .andExpect(status().isCreated())
                .andReturn();
        Long offerId = objectMapper.readTree(offerRes.getResponse().getContentAsString()).get("id").asLong();

        // Coordinator raises a Flood resource request for 150 kg FOOD in Wayanad
        MvcResult reqRes = mockMvc.perform(post("/api/requests")
                        .header("Authorization", "Bearer " + coordinatorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {
                              "title": "Wayanad Flood Relief Camp Food",
                              "category": "FOOD",
                              "place": "Wayanad Relief Camp 2",
                              "disasterType": "Flood",
                              "urgency": "CRITICAL",
                              "description": "Emergency cooked ration raw materials needed",
                              "requiredQuantity": 150,
                              "unit": "kg"
                            }
                            """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.remainingQuantity").value(150))
                .andExpect(jsonPath("$.status").value("OPEN"))
                .andReturn();
        Long requestId = objectMapper.readTree(reqRes.getResponse().getContentAsString()).get("id").asLong();

        // NGO sees open requests and donates 60 kg from their offer
        mockMvc.perform(get("/api/requests/open")
                        .header("Authorization", "Bearer " + partnerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));

        MvcResult donRes = mockMvc.perform(post("/api/requests/" + requestId + "/donate")
                        .header("Authorization", "Bearer " + partnerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {
                              "offerId": %d,
                              "quantity": 60,
                              "notes": "Packed and ready for volunteer pickup"
                            }
                            """.formatted(offerId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.donatedQuantity").value(60))
                .andExpect(jsonPath("$.status").value("PLEDGED"))
                .andReturn();
        Long donationId = objectMapper.readTree(donRes.getResponse().getContentAsString()).get("id").asLong();

        // Verify request remainingQuantity automatically reduced to 90 and status is PARTIALLY_FULFILLED
        mockMvc.perform(get("/api/requests/open")
                        .header("Authorization", "Bearer " + partnerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].remainingQuantity").value(90))
                .andExpect(jsonPath("$[0].status").value("PARTIALLY_FULFILLED"));

        // Verify NGO offer availableQuantity automatically reduced to 140 and status is PARTIALLY_ALLOCATED
        mockMvc.perform(get("/api/offers/" + offerId)
                        .header("Authorization", "Bearer " + partnerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.availableQuantity").value(140))
                .andExpect(jsonPath("$.status").value("PARTIALLY_ALLOCATED"));

        // Coordinator assigns volunteer
        mockMvc.perform(patch("/api/requests/donations/" + donationId + "/dispatch")
                        .header("Authorization", "Bearer " + coordinatorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"volunteerName\":\"Arjun Kumar\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DISPATCHED"))
                .andExpect(jsonPath("$.volunteerName").value("Arjun Kumar"));

        // Coordinator uploads Proof of Distribution image
        MockMultipartFile proofImage = new MockMultipartFile(
                "proofImage", "camp-delivery.jpg", MediaType.IMAGE_JPEG_VALUE, new byte[]{1, 2, 3, 4});
        mockMvc.perform(multipart("/api/requests/donations/" + donationId + "/proof")
                        .file(proofImage)
                        .param("proofNotes", "Distributed 60 kg rice to 45 families at Wayanad Camp 2")
                        .header("Authorization", "Bearer " + coordinatorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DISTRIBUTED"))
                .andExpect(jsonPath("$.hasProofImage").value(true));

        // NGO can view their donation & download/view the Proof of Distribution photo
        mockMvc.perform(get("/api/requests/donations/me")
                        .header("Authorization", "Bearer " + partnerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].hasProofImage").value(true))
                .andExpect(jsonPath("$[0].proofNotes").value("Distributed 60 kg rice to 45 families at Wayanad Camp 2"));

        mockMvc.perform(get("/api/requests/donations/" + donationId + "/proof-image")
                        .header("Authorization", "Bearer " + partnerToken))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.IMAGE_JPEG));
    }

    private String login(String email, String password) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString()).get("accessToken").asText();
    }
}
