package com.relieflink.services;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.relieflink.models.NotificationSeverity;
import com.relieflink.models.NotificationType;
import com.relieflink.models.OfferStatus;
import com.relieflink.models.ResourceOffer;
import com.relieflink.repos.ResourceOfferRepo;

import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
public class ResourceOfferExpiryServiceImpl implements ResourceOfferExpiryService {

	private static final List<OfferStatus> EXPIRABLE_STATUSES = List.of(
		OfferStatus.AVAILABLE,
		OfferStatus.PARTIALLY_ALLOCATED,
		OfferStatus.ALLOCATED
	);

	@Autowired
	private ResourceOfferRepo resourceOfferRepo;

	@Autowired
	private AuditService auditService;

	@Autowired
	private NotificationService notificationService;

	@Autowired
	private NotificationRecipientService recipientService;

	@Override
	@Scheduled(fixedDelayString = "${app.offers.expiry-check-interval-ms:60000}")
	@Transactional
	public int expireOverdueOffers() {
		LocalDateTime now = LocalDateTime.now();
		List<ResourceOffer> overdue = resourceOfferRepo.findByStatusInAndAvailableUntilLessThanEqual(
			EXPIRABLE_STATUSES,
			now
		);

		int count = 0;
		for (ResourceOffer offer : overdue) {
			OfferStatus previousStatus = offer.getStatus();
			if (!EXPIRABLE_STATUSES.contains(previousStatus)) {
				continue;
			}
			offer.setStatus(OfferStatus.EXPIRED);
			resourceOfferRepo.saveAndFlush(offer);
			auditService.recordEvent(
				null,
				OfferValidationSupport.ENTITY_TYPE_OFFER,
				offer.getId(),
				"OFFER_EXPIRED",
				"SYSTEM_AUTO_EXPIRY: Resource offer #" + offer.getId()
					+ " transitioned from " + previousStatus.name()
					+ " to EXPIRED after availability deadline " + offer.getAvailableUntil() + "."
			);
			recipientService.resolvePartnerOwner(offer).ifPresent(owner ->
				notificationService.notifyUser(
					owner,
					NotificationType.OFFER_EXPIRED,
					NotificationSeverity.WARNING,
					"Resource offer expired",
					"Your resource offer #" + offer.getId() + " (" + offer.getResourceName() + ") has expired.",
					OfferValidationSupport.ENTITY_TYPE_OFFER,
					offer.getId(),
					"OFFER_EXPIRED:" + offer.getId()
				)
			);
			count++;
		}

		if (count > 0) {
			log.info("Expired {} overdue resource offer(s).", count);
		}
		return count;
	}
}
