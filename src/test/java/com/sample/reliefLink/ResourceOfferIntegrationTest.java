package com.sample.reliefLink;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sample.reliefLink.audit.repository.AuditEventRepository;
import com.sample.reliefLink.auth.AppUserRepository;
import com.sample.reliefLink.offer.entity.ResourceOffer;
import com.sample.reliefLink.offer.enums.OfferStatus;
import com.sample.reliefLink.offer.repository.ResourceOfferRepository;
import com.sample.reliefLink.offer.service.OfferAllocationContract;
import com.sample.reliefLink.offer.service.ResourceOfferService;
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

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ResourceOfferIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private ResourceOfferRepository offerRepository;
    @Autowired private PartnerRepository partnerRepository;
    @Autowired private PartnerVerificationHistoryRepository historyRepository;
    @Autowired private AppUserRepository appUserRepository;
    @Autowired private AuditEventRepository auditEventRepository;
    @Autowired private ResourceDonationRepository donationRepository;
    @Autowired private ResourceRequestRepository requestRepository;
    @Autowired private OfferAllocationContract allocationContract;
    @Autowired private ResourceOfferService offerService;

    @BeforeEach
    void cleanData() {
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
    void fullResourceOfferLifecycleFilteringPaginationDashboardAndCoordinatorCatalogue() throws Exception {
        String reviewerToken = login("reviewer@relieflink.org", "Reviewer@1234");
        String coordinatorToken = login("coordinator@relieflink.org", "Coordinator@1234");

        Long partner1Id = registerPartner("Alpha Relief", "alpha@relief.org");
        Long partner2Id = registerPartner("Beta Care", "beta@relief.org");
        String partner1Token = login("alpha@relief.org", "Password123!");
        String partner2Token = login("beta@relief.org", "Password123!");

        String futureStart = LocalDateTime.now().minusHours(1).format(DateTimeFormatter.ISO_LOCAL_DATE_TIME);
        String futureEnd = LocalDateTime.now().plusDays(5).format(DateTimeFormatter.ISO_LOCAL_DATE_TIME);

        String foodOfferPayload = """
            {
              "category": "FOOD",
              "title": "Rice & Lentil Kits",
              "description": "10kg sealed dry ration packs",
              "quantity": 100,
              "unit": "kits",
              "area": "North Zone",
              "availableFrom": "%s",
              "availableUntil": "%s"
            }
            """.formatted(futureStart, futureEnd);

        // Pending partner cannot publish offers -> 403
        mockMvc.perform(post("/api/offers")
                        .header("Authorization", "Bearer " + partner1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(foodOfferPayload))
                .andExpect(status().isForbidden());

        // Verify Partner 1 only (Partner 2 remains PENDING)
        mockMvc.perform(patch("/api/partners/" + partner1Id + "/verification")
                        .header("Authorization", "Bearer " + reviewerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"verificationStatus\":\"VERIFIED\"}"))
                .andExpect(status().isOk());

        // Negative quantity rejected -> 400
        mockMvc.perform(post("/api/offers")
                        .header("Authorization", "Bearer " + partner1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {
                              "category": "WATER",
                              "quantity": -5,
                              "unit": "litres",
                              "area": "North Zone",
                              "availableFrom": "%s",
                              "availableUntil": "%s"
                            }
                            """.formatted(futureStart, futureEnd)))
                .andExpect(status().isBadRequest());

        // Create FOOD offer
        MvcResult createResult = mockMvc.perform(post("/api/offers")
                        .header("Authorization", "Bearer " + partner1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(foodOfferPayload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("AVAILABLE"))
                .andExpect(jsonPath("$.availableQuantity").value(100))
                .andReturn();
        Long offerId = objectMapper.readTree(createResult.getResponse().getContentAsString()).get("id").asLong();

        // Create WATER offer expiring soon (within 24 hours) for dashboard expiration alert + filtering
        String soonEnd = LocalDateTime.now().plusHours(12).format(DateTimeFormatter.ISO_LOCAL_DATE_TIME);
        MvcResult waterResult = mockMvc.perform(post("/api/offers")
                        .header("Authorization", "Bearer " + partner1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {
                              "category": "WATER",
                              "title": "Bottled Water",
                              "quantity": 50,
                              "unit": "bottles",
                              "area": "South Zone",
                              "availableFrom": "%s",
                              "availableUntil": "%s"
                            }
                            """.formatted(futureStart, soonEnd)))
                .andExpect(status().isCreated())
                .andReturn();
        Long waterOfferId = objectMapper.readTree(waterResult.getResponse().getContentAsString()).get("id").asLong();

        // Ownership isolation: Partner 2 cannot view or update Partner 1's offer
        mockMvc.perform(get("/api/offers/" + offerId)
                        .header("Authorization", "Bearer " + partner2Token))
                .andExpect(status().isNotFound());

        // Search, filter & pagination on GET /api/offers/me
        mockMvc.perform(get("/api/offers/me?category=FOOD&keyword=Rice&page=0&size=5")
                        .header("Authorization", "Bearer " + partner1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].category").value("FOOD"));

        // Coordinator reserves 40 units via Allocation contract -> PARTIALLY_ALLOCATED
        allocationContract.reserveQuantity(offerId, new BigDecimal("40"), "coordinator@relieflink.org");

        // Updating total quantity below committed 40 -> 409 Conflict
        mockMvc.perform(patch("/api/offers/" + offerId + "/quantity")
                        .header("Authorization", "Bearer " + partner1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"quantity\":30}"))
                .andExpect(status().isConflict());

        // Updating total quantity to 150 -> available becomes 110
        mockMvc.perform(patch("/api/offers/" + offerId + "/quantity")
                        .header("Authorization", "Bearer " + partner1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"quantity\":150}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.quantity").value(150))
                .andExpect(jsonPath("$.availableQuantity").value(110))
                .andExpect(jsonPath("$.committedQuantity").value(40))
                .andExpect(jsonPath("$.status").value("PARTIALLY_ALLOCATED"));

        // Committed offer cannot be cancelled -> 409 Conflict
        mockMvc.perform(patch("/api/offers/" + offerId + "/cancel")
                        .header("Authorization", "Bearer " + partner1Token))
                .andExpect(status().isConflict());

        // Uncommitted water offer CAN be cancelled, and cancel is idempotent
        mockMvc.perform(patch("/api/offers/" + waterOfferId + "/cancel")
                        .header("Authorization", "Bearer " + partner1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));

        mockMvc.perform(patch("/api/offers/" + waterOfferId + "/cancel")
                        .header("Authorization", "Bearer " + partner1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));

        // Cancelled offer cannot have quantity modified -> 409 Conflict
        mockMvc.perform(patch("/api/offers/" + waterOfferId + "/quantity")
                        .header("Authorization", "Bearer " + partner1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"quantity\":60}"))
                .andExpect(status().isConflict());

        // Coordinator catalogue shows FOOD offer (1 item) and excludes CANCELLED offer
        mockMvc.perform(get("/api/coordinator/offers?area=North")
                        .header("Authorization", "Bearer " + coordinatorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].offerId").value(offerId));

        // Partner cannot call Coordinator catalogue -> 403
        mockMvc.perform(get("/api/coordinator/offers")
                        .header("Authorization", "Bearer " + partner1Token))
                .andExpect(status().isForbidden());

        // Dashboard reflects exact counts
        mockMvc.perform(get("/api/partners/me/dashboard")
                        .header("Authorization", "Bearer " + partner1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalOffers").value(2))
                .andExpect(jsonPath("$.partiallyAllocatedOffers").value(1))
                .andExpect(jsonPath("$.cancelledOffers").value(1))
                .andExpect(jsonPath("$.activeOffers").value(0));

        // Expired offer test via scheduler
        ResourceOffer waterOffer = offerRepository.findById(waterOfferId).orElseThrow();
        waterOffer.setStatus(OfferStatus.AVAILABLE);
        waterOffer.setAvailableFrom(LocalDateTime.now().minusDays(2));
        waterOffer.setAvailableUntil(LocalDateTime.now().minusMinutes(5));
        offerRepository.save(waterOffer);

        assertThatThrownBy(() -> allocationContract.reserveQuantity(waterOfferId, BigDecimal.ONE, "coordinator@relieflink.org"))
                .hasMessageContaining("expired");

        int expiredCount = offerService.expireElapsedOffers();
        assertThat(expiredCount).isEqualTo(1);
        assertThat(offerRepository.findById(waterOfferId).orElseThrow().getStatus()).isEqualTo(OfferStatus.EXPIRED);
        assertThat(partner2Id).isNotNull();
    }

    private Long registerPartner(String name, String email) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/partners")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {
                              "name": "%s",
                              "type": "NGO",
                              "contactPerson": "Contact Person",
                              "phone": "9876543210",
                              "serviceArea": "North Zone",
                              "email": "%s",
                              "password": "Password123!"
                            }
                            """.formatted(name, email)))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
    }

    private String login(String email, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("accessToken").asText();
    }
}
