package com.sample.reliefLink.offer.scheduler;

import com.sample.reliefLink.offer.service.ResourceOfferService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class OfferExpirationScheduler {

    private static final Logger log = LoggerFactory.getLogger(OfferExpirationScheduler.class);

    private final ResourceOfferService resourceOfferService;

    public OfferExpirationScheduler(ResourceOfferService resourceOfferService) {
        this.resourceOfferService = resourceOfferService;
    }

    @Scheduled(fixedDelayString = "${app.offers.expiration-check-ms:60000}")
    public void expireElapsedOffers() {
        int expiredCount = resourceOfferService.expireElapsedOffers();
        if (expiredCount > 0) {
            log.info("Marked {} elapsed resource offer(s) as EXPIRED", expiredCount);
        }
    }
}
