package com.relieflink.services;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.relieflink.config.TrackingProperties;
import com.relieflink.dto.TrackingBroadcastDTO;
import com.relieflink.models.DispatchTask;
import com.relieflink.models.NotificationSeverity;
import com.relieflink.models.NotificationType;
import com.relieflink.models.TrackingSession;
import com.relieflink.models.TrackingStatus;
import com.relieflink.repos.TrackingLocationRepo;
import com.relieflink.repos.TrackingSessionRepo;

import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
public class TrackingMaintenanceScheduler {

	@Autowired
	private TrackingSessionRepo trackingSessionRepo;

	@Autowired
	private TrackingLocationRepo trackingLocationRepo;

	@Autowired
	private TrackingProperties trackingProperties;

	@Autowired
	private TrackingWebSocketService trackingWebSocketService;

	@Autowired
	private AuditService auditService;

	@Autowired
	private NotificationService notificationService;

	@Autowired
	private NotificationRecipientService recipientService;

	@Scheduled(fixedDelay = 30000)
	@Transactional
	public void detectStaleSignals() {
		if (!trackingProperties.isEnabled()) {
			return;
		}
		LocalDateTime now = LocalDateTime.now();
		LocalDateTime signalLostCutoff = now.minusSeconds(trackingProperties.getSignalLostThresholdSeconds());

		List<TrackingSession> candidates = trackingSessionRepo.findAllActiveByStatuses(
			List.of(TrackingStatus.ACTIVE, TrackingStatus.WAITING_FOR_LOCATION)
		);

		for (TrackingSession session : candidates) {
			LocalDateTime referenceTime = session.getLastLocationAt() != null
				? session.getLastLocationAt()
				: session.getStartedAt();
			if (referenceTime == null || !referenceTime.isBefore(signalLostCutoff)) {
				continue;
			}
			if (session.getStatus() == TrackingStatus.SIGNAL_LOST && session.isSignalLostNotified()) {
				continue;
			}

			session.setStatus(TrackingStatus.SIGNAL_LOST);
			boolean firstNotice = !session.isSignalLostNotified();
			session.setSignalLostNotified(true);
			TrackingSession saved = trackingSessionRepo.saveAndFlush(session);

			DispatchTask task = saved.getDispatchTask();
			if (firstNotice && task != null) {
				auditService.recordEvent(
					null,
					TrackingSupport.ENTITY_TYPE_TRACKING,
					saved.getId(),
					"TRACKING_SIGNAL_LOST",
					"No GPS updates received within " + trackingProperties.getSignalLostThresholdSeconds()
						+ " seconds for Dispatch #" + task.getId() + "."
				);
				if (task.getAllocation() != null && task.getAllocation().getNeed() != null) {
					notificationService.notifyUsers(
						recipientService.getCoordinatorsForArea(task.getAllocation().getNeed().getArea()),
						NotificationType.TRACKING_INTERRUPTED,
						NotificationSeverity.WARNING,
						"Delivery tracking signal lost",
						"No recent GPS coordinates received for "
							+ TrackingSupport.formatDeliveryReference(task.getId()) + ".",
						DispatchSupport.ENTITY_TYPE_DISPATCH,
						task.getId(),
						"TRACKING_SIGNAL_LOST:" + saved.getId() + ":" + System.nanoTime()
					);
				}
			}

			if (task != null) {
				TrackingBroadcastDTO broadcast = TrackingSupport.toBroadcastDTO(task, saved, trackingProperties, now);
				trackingWebSocketService.broadcastAfterCommit(task, broadcast);
			}
		}
	}

	@Scheduled(cron = "0 30 2 * * *")
	@Transactional
	public void purgeExpiredRoutePoints() {
		LocalDateTime cutoff = LocalDateTime.now().minusDays(trackingProperties.getHistoryRetentionDays());
		int deleted = trackingLocationRepo.deleteExpiredCompletedLocations(cutoff);
		if (deleted > 0) {
			log.info("Purged {} expired tracking location rows older than {} days.",
				deleted, trackingProperties.getHistoryRetentionDays());
		}
	}
}
