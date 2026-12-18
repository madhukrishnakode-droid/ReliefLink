package com.sample.reliefLink;

import com.sample.reliefLink.audit.repository.AuditEventRepository;
import com.sample.reliefLink.offer.entity.ResourceOffer;
import com.sample.reliefLink.offer.enums.OfferStatus;
import com.sample.reliefLink.offer.enums.ResourceCategory;
import com.sample.reliefLink.offer.repository.ResourceOfferRepository;
import com.sample.reliefLink.offer.service.OfferAllocationContract;
import com.sample.reliefLink.partner.entity.PartnerOrganization;
import com.sample.reliefLink.partner.enums.VerificationStatus;
import com.sample.reliefLink.partner.repository.PartnerRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
class OfferConcurrencyIntegrationTest {

    @Autowired private OfferAllocationContract allocationContract;
    @Autowired private ResourceOfferRepository offerRepository;
    @Autowired private PartnerRepository partnerRepository;
    @Autowired private AuditEventRepository auditEventRepository;

    @BeforeEach
    void setup() {
        auditEventRepository.deleteAll();
        offerRepository.deleteAll();
        partnerRepository.deleteAll();
    }

    @Test
    void concurrentAllocationsNeverOverAllocateOrGoNegative() throws Exception {
        PartnerOrganization partner = new PartnerOrganization();
        partner.setName("Concurrent Relief Org");
        partner.setType("NGO");
        partner.setContactPerson("Test Lead");
        partner.setPhone("9876543210");
        partner.setServiceArea("Central Zone");
        partner.setEmail("concurrent@relief.org");
        partner.setVerificationStatus(VerificationStatus.VERIFIED);
        partner = partnerRepository.save(partner);

        ResourceOffer offer = new ResourceOffer();
        offer.setPartner(partner);
        offer.setCategory(ResourceCategory.WATER);
        offer.setTitle("Drinking Water Tanks");
        offer.setQuantity(new BigDecimal("100.00"));
        offer.setAvailableQuantity(new BigDecimal("100.00"));
        offer.setUnit("litres");
        offer.setArea("Central Zone");
        offer.setAvailableFrom(LocalDateTime.now().minusHours(1));
        offer.setAvailableUntil(LocalDateTime.now().plusDays(2));
        offer.setStatus(OfferStatus.AVAILABLE);
        Long offerId = offerRepository.save(offer).getId();

        int threads = 8;
        BigDecimal requestAmount = new BigDecimal("25.00"); // Max 4 can succeed out of 8
        ExecutorService executor = Executors.newFixedThreadPool(threads);
        CountDownLatch startLatch = new CountDownLatch(1);
        List<Callable<Boolean>> tasks = new ArrayList<>();

        for (int i = 0; i < threads; i++) {
            final int idx = i;
            tasks.add(() -> {
                startLatch.await();
                try {
                    allocationContract.reserveQuantity(offerId, requestAmount, "coord" + idx + "@relieflink.org");
                    return true;
                } catch (Exception ex) {
                    return false;
                }
            });
        }

        List<Future<Boolean>> futures = new ArrayList<>();
        for (Callable<Boolean> task : tasks) {
            futures.add(executor.submit(task));
        }
        startLatch.countDown();

        int successes = 0;
        for (Future<Boolean> future : futures) {
            if (Boolean.TRUE.equals(future.get())) {
                successes++;
            }
        }
        executor.shutdown();

        ResourceOffer finalOffer = offerRepository.findById(offerId).orElseThrow();
        assertThat(successes).isEqualTo(4);
        assertThat(finalOffer.getAvailableQuantity()).isEqualByComparingTo("0.00");
        assertThat(finalOffer.getStatus()).isEqualTo(OfferStatus.FULLY_ALLOCATED);
    }
}
