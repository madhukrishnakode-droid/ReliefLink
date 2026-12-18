package com.relieflink.services;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.relieflink.models.AidNeed;
import com.relieflink.models.NeedStatus;
import com.relieflink.models.NotificationSeverity;
import com.relieflink.models.NotificationType;
import com.relieflink.models.User;
import com.relieflink.repos.AidNeedRepo;

import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
public class NeedExpiryServiceImpl implements NeedExpiryService {

	private static final List<NeedStatus> EXPIRABLE_STATUSES = List.of(
		NeedStatus.PENDING,
		NeedStatus.OPEN,
		NeedStatus.PARTIALLY_FULFILLED
	);

	@Autowired
	private AidNeedRepo aidNeedRepo;

	@Autowired
	private AuditService auditService;

	@Autowired
	private NotificationService notificationService;

	@Autowired
	private NotificationRecipientService recipientService;

	@Override
	@Scheduled(fixedDelayString = "${app.needs.expiry-check-interval-ms:60000}")
	@Transactional
	public int expireOverdueNeeds() {
		LocalDateTime now = LocalDateTime.now();
		List<AidNeed> overdueNeeds = aidNeedRepo.findByStatusInAndValidUntilBefore(EXPIRABLE_STATUSES, now);
		List<User> coordinators = overdueNeeds.isEmpty() ? List.of() : recipientService.getAllCoordinators();

		int expiredCount = 0;
		for (AidNeed need : overdueNeeds) {
			NeedStatus previousStatus = need.getStatus();
			if (!EXPIRABLE_STATUSES.contains(previousStatus)) {
				continue;
			}
			need.setStatus(NeedStatus.EXPIRED);
			aidNeedRepo.saveAndFlush(need);
			auditService.recordEvent(
				null,
				NeedValidationSupport.ENTITY_TYPE_NEED,
				need.getId(),
				"NEED_EXPIRED",
				"SYSTEM_AUTO_EXPIRY: Community need #" + need.getId()
					+ " transitioned from " + previousStatus.name()
					+ " to EXPIRED after validity deadline " + need.getValidUntil() + "."
			);
			notificationService.notifyUsers(
				coordinators,
				NotificationType.NEED_EXPIRED,
				NotificationSeverity.WARNING,
				"Community need expired",
				"Need #" + need.getId() + " (" + need.getCategory() + ", " + need.getArea() + ") expired automatically.",
				NeedValidationSupport.ENTITY_TYPE_NEED,
				need.getId(),
				"NEED_EXPIRED:" + need.getId()
			);
			expiredCount++;
		}

		if (expiredCount > 0) {
			log.info("Expired {} overdue community need(s).", expiredCount);
		}
		return expiredCount;
	}
}
