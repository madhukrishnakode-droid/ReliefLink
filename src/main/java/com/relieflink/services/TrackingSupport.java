package com.relieflink.services;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.EnumSet;
import java.util.Set;

import com.relieflink.config.TrackingProperties;
import com.relieflink.dto.TrackingBroadcastDTO;
import com.relieflink.dto.TrackingPointDTO;
import com.relieflink.dto.TrackingSessionHistoryDTO;
import com.relieflink.models.DispatchStatus;
import com.relieflink.models.DispatchTask;
import com.relieflink.models.TrackingLocation;
import com.relieflink.models.TrackingSession;
import com.relieflink.models.TrackingStatus;

final class TrackingSupport {

	static final String ENTITY_TYPE_TRACKING = "TrackingSession";
	static final Set<DispatchStatus> IN_PROGRESS_DISPATCH_STATUSES = EnumSet.of(
		DispatchStatus.ASSIGNED,
		DispatchStatus.ACCEPTED,
		DispatchStatus.PICKED_UP
	);
	static final Set<DispatchStatus> TRACKABLE_DISPATCH_STATUSES = EnumSet.of(
		DispatchStatus.ACCEPTED,
		DispatchStatus.PICKED_UP
	);
	static final Set<TrackingStatus> ACTIVE_TRACKING_STATUSES = EnumSet.of(
		TrackingStatus.ACTIVE,
		TrackingStatus.WAITING_FOR_LOCATION,
		TrackingStatus.PAUSED,
		TrackingStatus.SIGNAL_LOST
	);

	private TrackingSupport() {
	}

	static String formatDeliveryReference(Long dispatchTaskId) {
		return dispatchTaskId == null ? "DLV-UNKNOWN" : String.format("DLV-%05d", dispatchTaskId);
	}

	static Double toDouble(BigDecimal value) {
		return value != null ? value.doubleValue() : null;
	}

	static String resolveSignalFreshness(
			TrackingSession session,
			TrackingProperties properties,
			LocalDateTime now) {
		if (session == null) {
			return "NOT_STARTED";
		}
		TrackingStatus status = session.getStatus();
		if (status == TrackingStatus.COMPLETED || status == TrackingStatus.CANCELLED) {
			return "STOPPED";
		}
		if (status == TrackingStatus.PAUSED) {
			return "PAUSED";
		}
		LocalDateTime lastLoc = session.getLastLocationAt();
		if (lastLoc == null) {
			if (status == TrackingStatus.SIGNAL_LOST) {
				return "SIGNAL_LOST";
			}
			return "WAITING_FOR_LOCATION";
		}
		long ageSeconds = Math.max(0L, Duration.between(lastLoc, now).getSeconds());
		if (ageSeconds > properties.getSignalLostThresholdSeconds() || status == TrackingStatus.SIGNAL_LOST) {
			return "SIGNAL_LOST";
		}
		if (ageSeconds > properties.getDelayedThresholdSeconds()) {
			return "DELAYED";
		}
		return "LIVE";
	}

	static TrackingStatus resolveEffectiveTrackingStatus(
			DispatchTask task,
			TrackingSession latestSession,
			TrackingProperties properties,
			LocalDateTime now) {
		if (latestSession == null) {
			if (task.getStatus() == DispatchStatus.CANCELLED) {
				return TrackingStatus.CANCELLED;
			}
			if (task.getStatus() == DispatchStatus.DELIVERED || task.getStatus() == DispatchStatus.CONFIRMED) {
				return TrackingStatus.COMPLETED;
			}
			return TrackingStatus.NOT_STARTED;
		}
		if (latestSession.getStatus() == TrackingStatus.COMPLETED || latestSession.getStatus() == TrackingStatus.CANCELLED) {
			return latestSession.getStatus();
		}
		if (latestSession.getStatus() == TrackingStatus.PAUSED) {
			return TrackingStatus.PAUSED;
		}
		LocalDateTime lastLoc = latestSession.getLastLocationAt();
		if (lastLoc == null) {
			return latestSession.getStatus();
		}
		long ageSeconds = Math.max(0L, Duration.between(lastLoc, now).getSeconds());
		if (ageSeconds > properties.getSignalLostThresholdSeconds()) {
			return TrackingStatus.SIGNAL_LOST;
		}
		return latestSession.getStatus();
	}

	static TrackingBroadcastDTO toBroadcastDTO(
			DispatchTask task,
			TrackingSession session,
			TrackingProperties properties,
			LocalDateTime now) {
		TrackingStatus effectiveStatus = resolveEffectiveTrackingStatus(task, session, properties, now);
		String freshness = resolveSignalFreshness(session, properties, now);
		boolean active = session != null && session.getActiveDispatchTaskId() != null;
		LocalDateTime lastUpdated = session != null
			? (session.getLastLocationAt() != null ? session.getLastLocationAt() : session.getUpdatedAt())
			: null;

		return new TrackingBroadcastDTO(
			task.getId(),
			session != null ? session.getId() : null,
			task.getStatus(),
			effectiveStatus,
			freshness,
			session != null ? toDouble(session.getLastLatitude()) : null,
			session != null ? toDouble(session.getLastLongitude()) : null,
			session != null ? session.getLastAccuracy() : null,
			session != null ? session.getLastSpeed() : null,
			session != null ? session.getLastHeading() : null,
			session != null ? session.getLastRecordedAt() : null,
			session != null ? session.getLastLocationAt() : null,
			session != null ? session.getTotalDistanceMeters() : 0.0,
			lastUpdated,
			session != null ? session.getStopReason() : null,
			active
		);
	}

	static TrackingPointDTO toPointDTO(TrackingLocation loc) {
		return new TrackingPointDTO(
			loc.getId(),
			loc.getLatitude().doubleValue(),
			loc.getLongitude().doubleValue(),
			loc.getAccuracy(),
			loc.getSpeed(),
			loc.getHeading(),
			loc.getDeviceRecordedAt(),
			loc.getReceivedAt(),
			loc.getSequenceNumber(),
			loc.getSegmentDistanceMeters(),
			loc.isFlaggedImplausible()
		);
	}

	static TrackingSessionHistoryDTO toSessionHistoryDTO(TrackingSession session) {
		return new TrackingSessionHistoryDTO(
			session.getId(),
			session.getVolunteer() != null ? session.getVolunteer().getName() : null,
			session.getStatus(),
			session.getStartedAt(),
			session.getEndedAt(),
			session.getTotalDistanceMeters(),
			session.getPointCount(),
			session.getStopReason()
		);
	}
}
