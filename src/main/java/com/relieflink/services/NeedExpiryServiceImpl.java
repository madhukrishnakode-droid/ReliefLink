package com.relieflink.services;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.relieflink.models.AidNeed;
import com.relieflink.models.NeedStatus;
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

	@Override
	@Scheduled(fixedDelayString = "${app.needs.expiry-check-interval-ms:60000}")
	@Transactional
	public int expireOverdueNeeds() {
		LocalDateTime now = LocalDateTime.now();
		List<AidNeed> overdueNeeds = aidNeedRepo.findByStatusInAndValidUntilBefore(EXPIRABLE_STATUSES, now);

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
			expiredCount++;
		}

		if (expiredCount > 0) {
			log.info("Expired {} overdue community need(s).", expiredCount);
		}
		return expiredCount;
	}
}
