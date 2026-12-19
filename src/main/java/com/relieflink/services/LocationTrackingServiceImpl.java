package com.relieflink.services;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Locale;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import com.relieflink.config.TrackingProperties;
import com.relieflink.dto.LocationUpdateRequest;
import com.relieflink.dto.TrackingBroadcastDTO;
import com.relieflink.exceptions.BadRequestException;
import com.relieflink.exceptions.ConflictException;
import com.relieflink.exceptions.ResourceNotFoundException;
import com.relieflink.exceptions.TooManyRequestsException;
import com.relieflink.models.DispatchTask;
import com.relieflink.models.NotificationSeverity;
import com.relieflink.models.NotificationType;
import com.relieflink.models.Role;
import com.relieflink.models.TrackingLocation;
import com.relieflink.models.TrackingSession;
import com.relieflink.models.TrackingStatus;
import com.relieflink.models.User;
import com.relieflink.repos.DispatchTaskRepo;
import com.relieflink.repos.TrackingLocationRepo;
import com.relieflink.repos.TrackingSessionRepo;
import com.relieflink.repos.UserRepo;
import com.relieflink.services.TrackingDistanceService.DistanceEvaluation;

@Service
public class LocationTrackingServiceImpl implements LocationTrackingService {

	private static final long MAX_FUTURE_SKEW_SECONDS = 120L;
	private static final long MAX_STALE_HOURS = 24L;
	private static final long RATE_WINDOW_MS = 60_000L;

	private final ConcurrentHashMap<String, Deque<Long>> rateBuckets = new ConcurrentHashMap<>();

	@Autowired
	private DispatchTaskRepo dispatchTaskRepo;

	@Autowired
	private TrackingSessionRepo trackingSessionRepo;

	@Autowired
	private TrackingLocationRepo trackingLocationRepo;

	@Autowired
	private UserRepo userRepo;

	@Autowired
	private TrackingDistanceService trackingDistanceService;

	@Autowired
	private TrackingWebSocketService trackingWebSocketService;

	@Autowired
	private TrackingProperties trackingProperties;

	@Autowired
	private AuditService auditService;

	@Autowired
	private NotificationService notificationService;

	@Autowired
	private NotificationRecipientService recipientService;

	@Override
	@Transactional(isolation = Isolation.READ_COMMITTED)
	public TrackingBroadcastDTO submitLocation(Long taskId, String volunteerEmail, LocationUpdateRequest request) {
		if (!trackingProperties.isEnabled()) {
			throw new ConflictException("Real-time delivery tracking is currently disabled.");
		}
		if (volunteerEmail == null || volunteerEmail.isBlank()) {
			throw new AccessDeniedException("Authenticated volunteer required.");
		}
		User volunteer = userRepo.findByEmail(volunteerEmail.trim().toLowerCase(Locale.ROOT))
			.orElseThrow(() -> new ResourceNotFoundException("Volunteer account not found."));
		if (!volunteer.isActive()) {
			throw new AccessDeniedException("This user account has been deactivated.");
		}
		if (volunteer.getRole() != Role.VOLUNTEER) {
			throw new AccessDeniedException("Only volunteers can submit delivery GPS coordinates.");
		}

		enforceRateLimit(volunteer.getId(), taskId);
		validateLocationRequest(request);

		DispatchTask task = dispatchTaskRepo.findByIdForUpdate(taskId)
			.orElseThrow(() -> new ResourceNotFoundException("Dispatch task not found with id: " + taskId));

		if (task.getVolunteer() == null || !task.getVolunteer().getId().equals(volunteer.getId())) {
			throw new AccessDeniedException("You are not the currently assigned volunteer for Dispatch #" + taskId + ".");
		}
		if (!TrackingSupport.TRACKABLE_DISPATCH_STATUSES.contains(task.getStatus())) {
			throw new ConflictException(
				"Tracking updates are only accepted when dispatch status is ACCEPTED or PICKED_UP (current: "
				+ task.getStatus().name() + ")."
			);
		}

		TrackingSession session = trackingSessionRepo.findActiveByDispatchTaskIdForUpdate(taskId)
			.orElseThrow(() -> new ConflictException(
				"No active tracking session exists for Dispatch #" + taskId + "."
			));

		if (!session.getVolunteer().getId().equals(volunteer.getId())) {
			throw new AccessDeniedException("Tracking session belongs to a different volunteer assignment.");
		}
		if (session.getStatus() == TrackingStatus.COMPLETED || session.getStatus() == TrackingStatus.CANCELLED) {
			throw new ConflictException("Tracking session #" + session.getId() + " has already ended.");
		}
		if (session.getStatus() == TrackingStatus.PAUSED) {
			throw new ConflictException(
				"Tracking is paused for Dispatch #" + taskId + ". Resume location sharing before submitting updates."
			);
		}

		String clientEventId = request.getClientEventId().trim();
		LocalDateTime now = LocalDateTime.now();
		if (trackingLocationRepo.existsByTrackingSessionIdAndClientEventId(session.getId(), clientEventId)) {
			return TrackingSupport.toBroadcastDTO(task, session, trackingProperties, now);
		}

		LocalDateTime recordedAt = LocalDateTime.ofInstant(request.getRecordedAt(), ZoneId.systemDefault());
		boolean outOfOrder = session.getLastRecordedAt() != null && recordedAt.isBefore(session.getLastRecordedAt());

		DistanceEvaluation distEval = trackingDistanceService.evaluateSegment(
			session,
			request.getLatitude(),
			request.getLongitude(),
			request.getAccuracy(),
			recordedAt
		);

		TrackingLocation point = new TrackingLocation();
		point.setTrackingSession(session);
		point.setLatitude(BigDecimal.valueOf(request.getLatitude()).setScale(7, RoundingMode.HALF_UP));
		point.setLongitude(BigDecimal.valueOf(request.getLongitude()).setScale(7, RoundingMode.HALF_UP));
		point.setAccuracy(request.getAccuracy());
		point.setSpeed(request.getSpeed());
		point.setHeading(request.getHeading());
		point.setDeviceRecordedAt(recordedAt);
		point.setReceivedAt(now);
		point.setClientEventId(clientEventId);
		point.setSequenceNumber(request.getSequenceNumber());
		point.setSegmentDistanceMeters(distEval.segmentMeters());
		point.setDistanceCounted(distEval.distanceCounted());
		point.setFlaggedImplausible(distEval.flaggedImplausible());
		trackingLocationRepo.saveAndFlush(point);

		boolean wasSignalLost = session.isSignalLostNotified() || session.getStatus() == TrackingStatus.SIGNAL_LOST;
		if (!outOfOrder && !distEval.flaggedImplausible()) {
			session.setLastLatitude(point.getLatitude());
			session.setLastLongitude(point.getLongitude());
			session.setLastAccuracy(point.getAccuracy());
			session.setLastSpeed(point.getSpeed());
			session.setLastHeading(point.getHeading());
			session.setLastRecordedAt(recordedAt);
			session.setLastLocationAt(now);
			session.setLastHeartbeatAt(now);
			session.setStatus(TrackingStatus.ACTIVE);
			session.setSignalLostNotified(false);
		} else if (!outOfOrder && session.getLastLatitude() == null) {
			session.setLastLatitude(point.getLatitude());
			session.setLastLongitude(point.getLongitude());
			session.setLastAccuracy(point.getAccuracy());
			session.setLastRecordedAt(recordedAt);
			session.setLastLocationAt(now);
			session.setLastHeartbeatAt(now);
			session.setStatus(TrackingStatus.ACTIVE);
		}

		if (distEval.distanceCounted()) {
			session.setTotalDistanceMeters(session.getTotalDistanceMeters() + distEval.segmentMeters());
		}
		session.setPointCount(session.getPointCount() + 1);
		TrackingSession savedSession = trackingSessionRepo.saveAndFlush(session);

		if (wasSignalLost && !outOfOrder) {
			auditService.recordEvent(
				volunteer,
				TrackingSupport.ENTITY_TYPE_TRACKING,
				savedSession.getId(),
				"TRACKING_SIGNAL_RESTORED",
				"GPS tracking signal restored for Dispatch #" + taskId + "."
			);
			if (task.getAllocation() != null && task.getAllocation().getNeed() != null) {
				notificationService.notifyUsers(
					recipientService.getCoordinatorsForArea(task.getAllocation().getNeed().getArea()),
					NotificationType.TRACKING_RESUMED,
					NotificationSeverity.INFO,
					"Delivery GPS signal restored",
					"Live GPS updates resumed for " + TrackingSupport.formatDeliveryReference(taskId) + ".",
					DispatchSupport.ENTITY_TYPE_DISPATCH,
					taskId,
					"TRACKING_SIGNAL_RESTORED:" + savedSession.getId() + ":" + System.nanoTime()
				);
			}
		}

		TrackingBroadcastDTO broadcast = TrackingSupport.toBroadcastDTO(task, savedSession, trackingProperties, now);
		trackingWebSocketService.broadcastAfterCommit(task, broadcast);
		return broadcast;
	}

	private void enforceRateLimit(Long volunteerId, Long taskId) {
		int maxPerMinute = trackingProperties.getRateLimitPerMinute();
		String key = volunteerId + ":" + taskId;
		long nowMs = System.currentTimeMillis();
		Deque<Long> timestamps = rateBuckets.computeIfAbsent(key, k -> new ArrayDeque<>());
		synchronized (timestamps) {
			while (!timestamps.isEmpty() && nowMs - timestamps.peekFirst() > RATE_WINDOW_MS) {
				timestamps.pollFirst();
			}
			if (timestamps.size() >= maxPerMinute) {
				throw new TooManyRequestsException(
					"Too many location updates submitted for Dispatch #" + taskId + ". Please wait before sending again."
				);
			}
			timestamps.addLast(nowMs);
		}
	}

	private void validateLocationRequest(LocationUpdateRequest request) {
		if (request == null) {
			throw new BadRequestException("Location update payload is required.");
		}
		Double lat = request.getLatitude();
		Double lon = request.getLongitude();
		Double accuracy = request.getAccuracy();
		if (lat == null || !Double.isFinite(lat) || lat < -90.0 || lat > 90.0) {
			throw new BadRequestException("Latitude must be a finite number between -90 and 90.");
		}
		if (lon == null || !Double.isFinite(lon) || lon < -180.0 || lon > 180.0) {
			throw new BadRequestException("Longitude must be a finite number between -180 and 180.");
		}
		if (accuracy == null || !Double.isFinite(accuracy) || accuracy < 0.0) {
			throw new BadRequestException("GPS accuracy must be a non-negative finite number.");
		}
		if (request.getSpeed() != null && (!Double.isFinite(request.getSpeed()) || request.getSpeed() < 0.0)) {
			throw new BadRequestException("Speed must be a non-negative finite number when provided.");
		}
		if (request.getHeading() != null
				&& (!Double.isFinite(request.getHeading()) || request.getHeading() < 0.0 || request.getHeading() > 360.0)) {
			throw new BadRequestException("Heading must be between 0 and 360 degrees when provided.");
		}
		if (request.getRecordedAt() == null) {
			throw new BadRequestException("Device recorded timestamp is required.");
		}
		Instant nowInstant = Instant.now();
		if (request.getRecordedAt().isAfter(nowInstant.plusSeconds(MAX_FUTURE_SKEW_SECONDS))) {
			throw new BadRequestException("Device recorded timestamp cannot be significantly in the future.");
		}
		if (request.getRecordedAt().isBefore(nowInstant.minusSeconds(MAX_STALE_HOURS * 3600L))) {
			throw new BadRequestException("Device recorded timestamp is too old to record.");
		}
		if (request.getClientEventId() == null || request.getClientEventId().isBlank()) {
			throw new BadRequestException("Client event identifier is required.");
		}
	}
}
