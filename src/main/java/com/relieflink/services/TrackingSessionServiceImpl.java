package com.relieflink.services;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import com.relieflink.config.TrackingProperties;
import com.relieflink.dto.PagedResponse;
import com.relieflink.dto.TrackingBroadcastDTO;
import com.relieflink.dto.TrackingDetailsDTO;
import com.relieflink.dto.TrackingPointDTO;
import com.relieflink.dto.TrackingSessionHistoryDTO;
import com.relieflink.dto.TrackingSummaryDTO;
import com.relieflink.exceptions.BadRequestException;
import com.relieflink.exceptions.ConflictException;
import com.relieflink.exceptions.ResourceNotFoundException;
import com.relieflink.models.AidNeed;
import com.relieflink.models.Allocation;
import com.relieflink.models.DispatchStatus;
import com.relieflink.models.DispatchTask;
import com.relieflink.models.NotificationSeverity;
import com.relieflink.models.NotificationType;
import com.relieflink.models.PartnerOrganization;
import com.relieflink.models.ResourceOffer;
import com.relieflink.models.Role;
import com.relieflink.models.TrackingLocation;
import com.relieflink.models.TrackingSession;
import com.relieflink.models.TrackingStatus;
import com.relieflink.models.User;
import com.relieflink.repos.DispatchTaskRepo;
import com.relieflink.repos.TrackingLocationRepo;
import com.relieflink.repos.TrackingSessionRepo;
import com.relieflink.repos.UserRepo;

@Service
public class TrackingSessionServiceImpl implements TrackingSessionService {

	private static final int MAX_PAGE_SIZE = 50;

	@Autowired
	private TrackingSessionRepo trackingSessionRepo;

	@Autowired
	private TrackingLocationRepo trackingLocationRepo;

	@Autowired
	private DispatchTaskRepo dispatchTaskRepo;

	@Autowired
	private UserRepo userRepo;

	@Autowired
	private TrackingAuthorizationService trackingAuthorizationService;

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
	public TrackingSession startSessionOnAccept(DispatchTask task, User volunteer, LocalDateTime now) {
		TrackingSession existing = trackingSessionRepo.findActiveByDispatchTaskIdForUpdate(task.getId()).orElse(null);
		if (existing != null) {
			if (existing.getVolunteer() != null && existing.getVolunteer().getId().equals(volunteer.getId())) {
				return existing;
			}
			closeSessionInternal(existing, TrackingStatus.CANCELLED, "Superseded by new volunteer acceptance", now);
		}

		TrackingSession session = new TrackingSession();
		session.setDispatchTask(task);
		session.setVolunteer(volunteer);
		session.setActiveDispatchTaskId(task.getId());
		session.setStatus(TrackingStatus.WAITING_FOR_LOCATION);
		session.setStartedAt(now);
		session.setLastHeartbeatAt(now);
		session.setTotalDistanceMeters(0.0);
		session.setPointCount(0);

		TrackingSession saved = trackingSessionRepo.saveAndFlush(session);

		auditService.recordEvent(
			volunteer,
			TrackingSupport.ENTITY_TYPE_TRACKING,
			saved.getId(),
			"TRACKING_SESSION_STARTED",
			"Started tracking session #" + saved.getId() + " for Dispatch #" + task.getId()
				+ " (" + TrackingSupport.formatDeliveryReference(task.getId()) + ")."
		);

		long stamp = System.nanoTime();
		if (task.getAllocation() != null && task.getAllocation().getNeed() != null) {
			notificationService.notifyUsers(
				recipientService.getCoordinatorsForArea(task.getAllocation().getNeed().getArea()),
				NotificationType.TRACKING_STARTED,
				NotificationSeverity.INFO,
				"Delivery tracking started",
				"Volunteer " + volunteer.getName() + " accepted "
					+ TrackingSupport.formatDeliveryReference(task.getId())
					+ " and initialized live delivery tracking.",
				DispatchSupport.ENTITY_TYPE_DISPATCH,
				task.getId(),
				"TRACKING_STARTED:" + saved.getId() + ":coord:" + stamp
			);
		}
		if (task.getAllocation() != null && task.getAllocation().getOffer() != null) {
			recipientService.resolvePartnerOwner(task.getAllocation().getOffer()).ifPresent(owner ->
				notificationService.notifyUser(
					owner,
					NotificationType.TRACKING_STARTED,
					NotificationSeverity.INFO,
					"Delivery tracking available",
					"Delivery tracking is now active for "
						+ TrackingSupport.formatDeliveryReference(task.getId()) + ".",
					DispatchSupport.ENTITY_TYPE_DISPATCH,
					task.getId(),
					"TRACKING_STARTED:" + saved.getId() + ":partner:" + stamp
				)
			);
		}

		TrackingBroadcastDTO broadcast = TrackingSupport.toBroadcastDTO(task, saved, trackingProperties, now);
		trackingWebSocketService.broadcastAfterCommit(task, broadcast);
		return saved;
	}

	@Override
	@Transactional(readOnly = true)
	public void notifyPhaseUpdated(DispatchTask task, LocalDateTime now) {
		TrackingSession active = trackingSessionRepo.findActiveWithDetailsByDispatchTaskId(task.getId()).orElse(null);
		TrackingBroadcastDTO broadcast = TrackingSupport.toBroadcastDTO(task, active, trackingProperties, now);
		trackingWebSocketService.broadcastAfterCommit(task, broadcast);
	}

	@Override
	@Transactional(isolation = Isolation.READ_COMMITTED)
	public void completeSessionOnDelivery(DispatchTask task, User volunteer, LocalDateTime now) {
		TrackingSession active = trackingSessionRepo.findActiveByDispatchTaskIdForUpdate(task.getId()).orElse(null);
		if (active == null) {
			return;
		}
		TrackingSession saved = closeSessionInternal(
			active,
			TrackingStatus.COMPLETED,
			"Physical delivery confirmed",
			now
		);

		auditService.recordEvent(
			volunteer,
			TrackingSupport.ENTITY_TYPE_TRACKING,
			saved.getId(),
			"TRACKING_SESSION_COMPLETED",
			"Stopped tracking session #" + saved.getId() + " for Dispatch #" + task.getId()
				+ " after physical delivery confirmation."
		);

		long stamp = System.nanoTime();
		if (task.getAllocation() != null && task.getAllocation().getNeed() != null) {
			notificationService.notifyUsers(
				recipientService.getCoordinatorsForArea(task.getAllocation().getNeed().getArea()),
				NotificationType.TRACKING_STOPPED,
				NotificationSeverity.SUCCESS,
				"Delivery completed — tracking stopped",
				"Physical delivery confirmed for " + TrackingSupport.formatDeliveryReference(task.getId())
					+ ". GPS tracking has automatically stopped.",
				DispatchSupport.ENTITY_TYPE_DISPATCH,
				task.getId(),
				"TRACKING_STOPPED:" + saved.getId() + ":coord:" + stamp
			);
		}
		if (task.getAllocation() != null && task.getAllocation().getOffer() != null) {
			recipientService.resolvePartnerOwner(task.getAllocation().getOffer()).ifPresent(owner ->
				notificationService.notifyUser(
					owner,
					NotificationType.TRACKING_STOPPED,
					NotificationSeverity.INFO,
					"Delivery arrived — tracking completed",
					"Delivery for " + TrackingSupport.formatDeliveryReference(task.getId())
						+ " was reported delivered and live tracking stopped.",
					DispatchSupport.ENTITY_TYPE_DISPATCH,
					task.getId(),
					"TRACKING_STOPPED:" + saved.getId() + ":partner:" + stamp
				)
			);
		}

		TrackingBroadcastDTO broadcast = TrackingSupport.toBroadcastDTO(task, saved, trackingProperties, now);
		trackingWebSocketService.broadcastAfterCommit(task, broadcast);
	}

	@Override
	@Transactional(isolation = Isolation.READ_COMMITTED)
	public void cancelSession(DispatchTask task, User actor, String reason, LocalDateTime now) {
		TrackingSession active = trackingSessionRepo.findActiveByDispatchTaskIdForUpdate(task.getId()).orElse(null);
		if (active == null) {
			return;
		}
		String stopReason = (reason != null && !reason.isBlank())
			? "Cancelled: " + reason.trim()
			: "Dispatch task cancelled";
		TrackingSession saved = closeSessionInternal(active, TrackingStatus.CANCELLED, stopReason, now);

		auditService.recordEvent(
			actor,
			TrackingSupport.ENTITY_TYPE_TRACKING,
			saved.getId(),
			"TRACKING_SESSION_CANCELLED",
			"Cancelled tracking session #" + saved.getId() + " for Dispatch #" + task.getId() + "."
		);

		TrackingBroadcastDTO broadcast = TrackingSupport.toBroadcastDTO(task, saved, trackingProperties, now);
		trackingWebSocketService.broadcastAfterCommit(task, broadcast);
	}

	@Override
	@Transactional(isolation = Isolation.READ_COMMITTED)
	public void closeSessionForReassignment(
			DispatchTask task,
			User actor,
			User previousVolunteer,
			String reason,
			LocalDateTime now) {
		TrackingSession active = trackingSessionRepo.findActiveByDispatchTaskIdForUpdate(task.getId()).orElse(null);
		if (active == null) {
			return;
		}
		String stopReason = (reason != null && !reason.isBlank())
			? "Reassigned: " + reason.trim()
			: "Task reassigned to another volunteer";
		TrackingSession saved = closeSessionInternal(active, TrackingStatus.CANCELLED, stopReason, now);

		auditService.recordEvent(
			actor,
			TrackingSupport.ENTITY_TYPE_TRACKING,
			saved.getId(),
			"TRACKING_SESSION_REASSIGNED",
			"Closed tracking session #" + saved.getId() + " on Dispatch #" + task.getId()
				+ " due to volunteer reassignment."
		);

		if (previousVolunteer != null) {
			notificationService.notifyUser(
				previousVolunteer,
				NotificationType.TRACKING_STOPPED,
				NotificationSeverity.INFO,
				"Tracking stopped due to reassignment",
				"Location tracking for " + TrackingSupport.formatDeliveryReference(task.getId())
					+ " stopped because the task was reassigned.",
				DispatchSupport.ENTITY_TYPE_DISPATCH,
				task.getId(),
				"TRACKING_REASSIGNED:" + saved.getId() + ":v" + previousVolunteer.getId() + ":" + System.nanoTime()
			);
		}

		TrackingBroadcastDTO broadcast = TrackingSupport.toBroadcastDTO(task, saved, trackingProperties, now);
		trackingWebSocketService.broadcastAfterCommit(task, broadcast);
		if (previousVolunteer != null) {
			trackingWebSocketService.broadcastToUsersAfterCommit(List.of(previousVolunteer), broadcast);
		}
	}

	@Override
	@Transactional(isolation = Isolation.READ_COMMITTED)
	public TrackingBroadcastDTO pauseTracking(Long taskId, String volunteerEmail, String reason) {
		User volunteer = loadActiveUser(volunteerEmail, Role.VOLUNTEER);
		DispatchTask task = dispatchTaskRepo.findByIdForUpdate(taskId)
			.orElseThrow(() -> new ResourceNotFoundException("Dispatch task not found with id: " + taskId));
		requireOwnedTrackableTask(task, volunteer, "pause tracking");

		TrackingSession session = trackingSessionRepo.findActiveByDispatchTaskIdForUpdate(taskId)
			.orElseThrow(() -> new ConflictException("No active tracking session exists for Dispatch #" + taskId + "."));

		if (session.getStatus() == TrackingStatus.PAUSED) {
			return TrackingSupport.toBroadcastDTO(task, session, trackingProperties, LocalDateTime.now());
		}

		LocalDateTime now = LocalDateTime.now();
		session.setStatus(TrackingStatus.PAUSED);
		session.setLastHeartbeatAt(now);
		TrackingSession saved = trackingSessionRepo.saveAndFlush(session);

		String reasonNote = (reason != null && !reason.isBlank()) ? " Reason: " + reason.trim() : "";
		auditService.recordEvent(
			volunteer,
			TrackingSupport.ENTITY_TYPE_TRACKING,
			saved.getId(),
			"TRACKING_PAUSED",
			"Volunteer paused location sharing for Dispatch #" + taskId + "." + reasonNote
		);
		notifyCoordinatorsTrackingWarning(
			task,
			NotificationType.TRACKING_INTERRUPTED,
			"Volunteer paused live tracking",
			"Volunteer " + volunteer.getName() + " paused location sharing for "
				+ TrackingSupport.formatDeliveryReference(taskId) + "." + reasonNote,
			"TRACKING_PAUSED:" + saved.getId() + ":" + System.nanoTime()
		);

		TrackingBroadcastDTO broadcast = TrackingSupport.toBroadcastDTO(task, saved, trackingProperties, now);
		trackingWebSocketService.broadcastAfterCommit(task, broadcast);
		return broadcast;
	}

	@Override
	@Transactional(isolation = Isolation.READ_COMMITTED)
	public TrackingBroadcastDTO resumeTracking(Long taskId, String volunteerEmail) {
		User volunteer = loadActiveUser(volunteerEmail, Role.VOLUNTEER);
		DispatchTask task = dispatchTaskRepo.findByIdForUpdate(taskId)
			.orElseThrow(() -> new ResourceNotFoundException("Dispatch task not found with id: " + taskId));
		requireOwnedTrackableTask(task, volunteer, "resume tracking");

		TrackingSession session = trackingSessionRepo.findActiveByDispatchTaskIdForUpdate(taskId)
			.orElseThrow(() -> new ConflictException("No active tracking session exists for Dispatch #" + taskId + "."));

		LocalDateTime now = LocalDateTime.now();
		TrackingStatus nextStatus = session.getLastLocationAt() != null
			? TrackingStatus.ACTIVE
			: TrackingStatus.WAITING_FOR_LOCATION;
		boolean wasPaused = session.getStatus() == TrackingStatus.PAUSED;
		session.setStatus(nextStatus);
		session.setLastHeartbeatAt(now);
		TrackingSession saved = trackingSessionRepo.saveAndFlush(session);

		if (wasPaused) {
			auditService.recordEvent(
				volunteer,
				TrackingSupport.ENTITY_TYPE_TRACKING,
				saved.getId(),
				"TRACKING_RESUMED",
				"Volunteer resumed location sharing for Dispatch #" + taskId + "."
			);
			notifyCoordinatorsTrackingInfo(
				task,
				NotificationType.TRACKING_RESUMED,
				"Live delivery tracking resumed",
				"Volunteer " + volunteer.getName() + " resumed location sharing for "
					+ TrackingSupport.formatDeliveryReference(taskId) + ".",
				"TRACKING_RESUMED:" + saved.getId() + ":" + System.nanoTime()
			);
		}

		TrackingBroadcastDTO broadcast = TrackingSupport.toBroadcastDTO(task, saved, trackingProperties, now);
		trackingWebSocketService.broadcastAfterCommit(task, broadcast);
		return broadcast;
	}

	@Override
	@Transactional(isolation = Isolation.READ_COMMITTED)
	public TrackingBroadcastDTO reportPermissionUnavailable(Long taskId, String volunteerEmail, String reason) {
		User volunteer = loadActiveUser(volunteerEmail, Role.VOLUNTEER);
		DispatchTask task = dispatchTaskRepo.findByIdForUpdate(taskId)
			.orElseThrow(() -> new ResourceNotFoundException("Dispatch task not found with id: " + taskId));
		requireOwnedTrackableTask(task, volunteer, "report location availability");

		TrackingSession session = trackingSessionRepo.findActiveByDispatchTaskIdForUpdate(taskId)
			.orElseThrow(() -> new ConflictException("No active tracking session exists for Dispatch #" + taskId + "."));

		LocalDateTime now = LocalDateTime.now();
		if (session.getStatus() != TrackingStatus.PAUSED) {
			session.setStatus(TrackingStatus.WAITING_FOR_LOCATION);
		}
		session.setLastHeartbeatAt(now);

		boolean notifyNow = !session.isPermissionDeniedNotified();
		if (notifyNow) {
			session.setPermissionDeniedNotified(true);
		}
		TrackingSession saved = trackingSessionRepo.saveAndFlush(session);

		if (notifyNow) {
			String reasonNote = (reason != null && !reason.isBlank()) ? " (" + reason.trim() + ")" : "";
			auditService.recordEvent(
				volunteer,
				TrackingSupport.ENTITY_TYPE_TRACKING,
				saved.getId(),
				"TRACKING_PERMISSION_UNAVAILABLE",
				"Location permission unavailable for Dispatch #" + taskId + reasonNote + "."
			);
			notifyCoordinatorsTrackingWarning(
				task,
				NotificationType.TRACKING_PERMISSION_DENIED,
				"Delivery GPS permission unavailable",
				"Location sharing is unavailable on the volunteer's device for "
					+ TrackingSupport.formatDeliveryReference(taskId) + reasonNote + ".",
				"TRACKING_PERMISSION_DENIED:" + saved.getId()
			);
		}

		TrackingBroadcastDTO broadcast = TrackingSupport.toBroadcastDTO(task, saved, trackingProperties, now);
		trackingWebSocketService.broadcastAfterCommit(task, broadcast);
		return broadcast;
	}

	@Override
	@Transactional(isolation = Isolation.READ_COMMITTED)
	public TrackingBroadcastDTO heartbeat(Long taskId, String volunteerEmail) {
		User volunteer = loadActiveUser(volunteerEmail, Role.VOLUNTEER);
		DispatchTask task = dispatchTaskRepo.findByIdForUpdate(taskId)
			.orElseThrow(() -> new ResourceNotFoundException("Dispatch task not found with id: " + taskId));
		requireOwnedTrackableTask(task, volunteer, "send tracking heartbeat");

		TrackingSession session = trackingSessionRepo.findActiveByDispatchTaskIdForUpdate(taskId)
			.orElseThrow(() -> new ConflictException("No active tracking session exists for Dispatch #" + taskId + "."));

		LocalDateTime now = LocalDateTime.now();
		session.setLastHeartbeatAt(now);
		TrackingSession saved = trackingSessionRepo.saveAndFlush(session);
		return TrackingSupport.toBroadcastDTO(task, saved, trackingProperties, now);
	}

	@Override
	@Transactional(readOnly = true)
	public PagedResponse<TrackingSummaryDTO> getDeliveries(
			String userEmail,
			String search,
			DispatchStatus status,
			String area,
			Boolean inProgress,
			int page,
			int size) {
		User viewer = loadActiveUser(userEmail, null);
		if (page < 0) {
			throw new BadRequestException("Page index must be 0 or greater.");
		}
		if (size < 1 || size > MAX_PAGE_SIZE) {
			throw new BadRequestException("Page size must be between 1 and " + MAX_PAGE_SIZE + ".");
		}

		List<DispatchTask> allTasks = dispatchTaskRepo.findAllWithTrackingDetails();
		List<Long> taskIds = allTasks.stream().map(DispatchTask::getId).toList();
		Map<Long, TrackingSession> latestSessionMap = loadLatestSessionsByTaskId(taskIds);
		LocalDateTime now = LocalDateTime.now();

		String searchTerm = search != null && !search.isBlank() ? search.trim().toLowerCase(Locale.ROOT) : null;
		String areaFilter = area != null && !area.isBlank() ? area.trim().toLowerCase(Locale.ROOT) : null;

		List<TrackingSummaryDTO> filtered = new ArrayList<>();
		for (DispatchTask task : allTasks) {
			if (!trackingAuthorizationService.canViewDeliverySummary(viewer, task)) {
				continue;
			}
			boolean authorizedPrecise = trackingAuthorizationService.canViewPreciseTracking(viewer, task);
			Allocation allocation = task.getAllocation();
			AidNeed need = allocation.getNeed();
			ResourceOffer offer = allocation.getOffer();
			PartnerOrganization partner = offer.getPartner();

			if (status != null && task.getStatus() != status) {
				continue;
			}
			boolean taskInProgress = TrackingSupport.IN_PROGRESS_DISPATCH_STATUSES.contains(task.getStatus());
			if (inProgress != null && inProgress.booleanValue() != taskInProgress) {
				continue;
			}
			if (areaFilter != null) {
				String deliveryArea = need.getArea() != null ? need.getArea().toLowerCase(Locale.ROOT) : "";
				String pickupArea = authorizedPrecise && offer.getArea() != null
					? offer.getArea().toLowerCase(Locale.ROOT)
					: "";
				if (!deliveryArea.contains(areaFilter) && !pickupArea.contains(areaFilter)) {
					continue;
				}
			}
			String reference = TrackingSupport.formatDeliveryReference(task.getId());
			if (searchTerm != null) {
				boolean matchesPublic = reference.toLowerCase(Locale.ROOT).contains(searchTerm)
					|| String.valueOf(task.getId()).contains(searchTerm)
					|| (need.getCategory() != null && need.getCategory().toLowerCase(Locale.ROOT).contains(searchTerm))
					|| (need.getArea() != null && need.getArea().toLowerCase(Locale.ROOT).contains(searchTerm));
				boolean matchesAuthorized = authorizedPrecise && (
					(offer.getResourceName() != null && offer.getResourceName().toLowerCase(Locale.ROOT).contains(searchTerm))
					|| (partner != null && partner.getName() != null && partner.getName().toLowerCase(Locale.ROOT).contains(searchTerm))
					|| (task.getVolunteer() != null && task.getVolunteer().getName() != null
						&& task.getVolunteer().getName().toLowerCase(Locale.ROOT).contains(searchTerm))
				);
				if (!matchesPublic && !matchesAuthorized) {
					continue;
				}
			}

			TrackingSession latestSession = latestSessionMap.get(task.getId());
			TrackingStatus effectiveStatus = TrackingSupport.resolveEffectiveTrackingStatus(
				task, latestSession, trackingProperties, now
			);
			String freshness = TrackingSupport.resolveSignalFreshness(latestSession, trackingProperties, now);
			boolean trackingAvailable = latestSession != null && (
				latestSession.getActiveDispatchTaskId() != null
				|| latestSession.getLastLatitude() != null
			);
			LocalDateTime lastUpdated = latestSession != null
				? (latestSession.getLastLocationAt() != null ? latestSession.getLastLocationAt() : latestSession.getUpdatedAt())
				: task.getUpdatedAt();

			TrackingSummaryDTO summary = new TrackingSummaryDTO();
			summary.setDispatchTaskId(task.getId());
			summary.setDeliveryReference(reference);
			summary.setCategory(need.getCategory());
			summary.setDeliveryArea(need.getArea());
			summary.setDeliveryStatus(task.getStatus());
			summary.setTrackingStatus(effectiveStatus);
			summary.setSignalFreshness(freshness);
			summary.setTrackingAvailable(trackingAvailable);
			summary.setAuthorizedForPreciseTracking(authorizedPrecise);
			summary.setInProgress(taskInProgress);
			summary.setLastUpdatedAt(lastUpdated);

			if (authorizedPrecise) {
				summary.setTrackingSessionId(latestSession != null ? latestSession.getId() : null);
				summary.setResourceName(offer.getResourceName());
				summary.setAllocatedQty(allocation.getAllocatedQty());
				summary.setUnit(need.getUnit());
				summary.setPickupArea(offer.getArea());
				summary.setPartnerName(partner != null ? partner.getName() : null);
				summary.setVolunteerName(task.getVolunteer() != null ? task.getVolunteer().getName() : null);
				summary.setTotalDistanceMeters(latestSession != null ? latestSession.getTotalDistanceMeters() : 0.0);
				summary.setStartedAt(latestSession != null ? latestSession.getStartedAt() : null);
				summary.setEndedAt(latestSession != null ? latestSession.getEndedAt() : null);
			}

			filtered.add(summary);
		}

		// Sort authorized in-progress active deliveries first, then newest task ID
		filtered.sort(
			Comparator.comparing(TrackingSummaryDTO::isAuthorizedForPreciseTracking).reversed()
				.thenComparing(TrackingSummaryDTO::isInProgress).reversed()
				.thenComparing(TrackingSummaryDTO::getDispatchTaskId, Comparator.reverseOrder())
		);

		int total = filtered.size();
		int totalPages = total == 0 ? 0 : (int) Math.ceil((double) total / size);
		int fromIdx = Math.min(page * size, total);
		int toIdx = Math.min(fromIdx + size, total);
		List<TrackingSummaryDTO> pageContent = filtered.subList(fromIdx, toIdx);

		return new PagedResponse<>(
			pageContent,
			page,
			size,
			total,
			totalPages,
			page == 0,
			totalPages == 0 || page >= totalPages - 1
		);
	}

	@Override
	@Transactional(readOnly = true)
	public TrackingDetailsDTO getDeliveryTrackingDetails(Long taskId, String userEmail) {
		User viewer = loadActiveUser(userEmail, null);
		DispatchTask task = dispatchTaskRepo.findDetailsById(taskId)
			.orElseThrow(() -> new ResourceNotFoundException("Dispatch task not found with id: " + taskId));

		boolean authorizedPrecise = trackingAuthorizationService.canViewPreciseTracking(viewer, task);
		List<TrackingSession> sessions = trackingSessionRepo.findHistoryByDispatchTaskId(taskId);
		TrackingSession latestSession = sessions.isEmpty() ? null : sessions.get(0);
		LocalDateTime now = LocalDateTime.now();

		TrackingStatus effectiveStatus = TrackingSupport.resolveEffectiveTrackingStatus(
			task, latestSession, trackingProperties, now
		);
		String freshness = TrackingSupport.resolveSignalFreshness(latestSession, trackingProperties, now);
		Allocation allocation = task.getAllocation();
		AidNeed need = allocation.getNeed();
		ResourceOffer offer = allocation.getOffer();
		PartnerOrganization partner = offer.getPartner();
		var proof = task.getDeliveryProof();

		TrackingDetailsDTO dto = new TrackingDetailsDTO();
		dto.setDispatchTaskId(task.getId());
		dto.setDeliveryReference(TrackingSupport.formatDeliveryReference(task.getId()));
		dto.setDeliveryStatus(task.getStatus());
		dto.setTrackingStatus(effectiveStatus);
		dto.setSignalFreshness(freshness);
		dto.setTrackingAvailable(
			latestSession != null
			&& (latestSession.getActiveDispatchTaskId() != null || latestSession.getLastLatitude() != null)
		);
		dto.setAuthorizedForPreciseTracking(authorizedPrecise);
		dto.setCanTransmit(
			authorizedPrecise
			&& viewer.getRole() == Role.VOLUNTEER
			&& task.getVolunteer() != null
			&& task.getVolunteer().getId().equals(viewer.getId())
			&& TrackingSupport.TRACKABLE_DISPATCH_STATUSES.contains(task.getStatus())
			&& latestSession != null
			&& latestSession.getActiveDispatchTaskId() != null
		);
		dto.setCategory(need.getCategory());
		dto.setDeliveryArea(need.getArea());
		dto.setInProgress(TrackingSupport.IN_PROGRESS_DISPATCH_STATUSES.contains(task.getStatus()));
		dto.setAssignedAt(task.getAssignedAt());
		dto.setAcceptedAt(task.getAcceptedAt());
		dto.setTrackingStartedAt(latestSession != null ? latestSession.getStartedAt() : null);
		dto.setPickedUpAt(task.getPickedUpAt());
		dto.setDeliveredAt(task.getDeliveredAt());
		dto.setConfirmedAt(proof != null ? proof.getConfirmedAt() : null);
		dto.setLastUpdatedAt(
			latestSession != null
				? (latestSession.getLastLocationAt() != null ? latestSession.getLastLocationAt() : latestSession.getUpdatedAt())
				: task.getUpdatedAt()
		);
		dto.setTrackingEndedAt(latestSession != null ? latestSession.getEndedAt() : null);
		dto.setStopReason(latestSession != null ? latestSession.getStopReason() : null);

		if (authorizedPrecise) {
			dto.setTrackingSessionId(latestSession != null ? latestSession.getId() : null);
			dto.setResourceName(offer.getResourceName());
			dto.setAllocatedQty(allocation.getAllocatedQty());
			dto.setUnit(need.getUnit());
			dto.setPickupArea(offer.getArea());
			dto.setPickupLatitude(TrackingSupport.toDouble(offer.getPickupLatitude()));
			dto.setPickupLongitude(TrackingSupport.toDouble(offer.getPickupLongitude()));
			dto.setDeliveryLatitude(TrackingSupport.toDouble(need.getDeliveryLatitude()));
			dto.setDeliveryLongitude(TrackingSupport.toDouble(need.getDeliveryLongitude()));
			dto.setPartnerId(partner != null ? partner.getId() : null);
			dto.setPartnerName(partner != null ? partner.getName() : null);
			dto.setVolunteerId(task.getVolunteer() != null ? task.getVolunteer().getId() : null);
			dto.setVolunteerName(task.getVolunteer() != null ? task.getVolunteer().getName() : null);
			dto.setLatitude(latestSession != null ? TrackingSupport.toDouble(latestSession.getLastLatitude()) : null);
			dto.setLongitude(latestSession != null ? TrackingSupport.toDouble(latestSession.getLastLongitude()) : null);
			dto.setAccuracy(latestSession != null ? latestSession.getLastAccuracy() : null);
			dto.setSpeed(latestSession != null ? latestSession.getLastSpeed() : null);
			dto.setHeading(latestSession != null ? latestSession.getLastHeading() : null);
			dto.setLastRecordedAt(latestSession != null ? latestSession.getLastRecordedAt() : null);
			dto.setTotalDistanceMeters(latestSession != null ? latestSession.getTotalDistanceMeters() : 0.0);
			dto.setPointCount(latestSession != null ? latestSession.getPointCount() : 0);
			dto.setUpdateIntervalSeconds(trackingProperties.getUpdateIntervalSeconds());
			dto.setStationaryHeartbeatSeconds(trackingProperties.getStationaryHeartbeatSeconds());
			dto.setMinimumMovementMeters(trackingProperties.getMinimumMovementMeters());
			dto.setDelayedThresholdSeconds(trackingProperties.getDelayedThresholdSeconds());
			dto.setSignalLostThresholdSeconds(trackingProperties.getSignalLostThresholdSeconds());
			List<TrackingSessionHistoryDTO> sessionDTOs = sessions.stream()
				.map(TrackingSupport::toSessionHistoryDTO)
				.toList();
			dto.setSessions(sessionDTOs);
		}

		return dto;
	}

	@Override
	@Transactional(readOnly = true)
	public TrackingBroadcastDTO getLatestLocation(Long taskId, String userEmail) {
		User viewer = loadActiveUser(userEmail, null);
		DispatchTask task = dispatchTaskRepo.findDetailsById(taskId)
			.orElseThrow(() -> new ResourceNotFoundException("Dispatch task not found with id: " + taskId));
		trackingAuthorizationService.requirePreciseTrackingAccess(viewer, task);

		List<TrackingSession> sessions = trackingSessionRepo.findHistoryByDispatchTaskId(taskId);
		TrackingSession latest = sessions.isEmpty() ? null : sessions.get(0);
		return TrackingSupport.toBroadcastDTO(task, latest, trackingProperties, LocalDateTime.now());
	}

	@Override
	@Transactional(readOnly = true)
	public List<TrackingPointDTO> getRouteHistory(Long taskId, String userEmail, Long sessionId, Integer maxPoints) {
		User viewer = loadActiveUser(userEmail, null);
		DispatchTask task = dispatchTaskRepo.findDetailsById(taskId)
			.orElseThrow(() -> new ResourceNotFoundException("Dispatch task not found with id: " + taskId));
		trackingAuthorizationService.requirePreciseTrackingAccess(viewer, task);

		List<TrackingSession> sessions = trackingSessionRepo.findHistoryByDispatchTaskId(taskId);
		if (sessions.isEmpty()) {
			return List.of();
		}

		TrackingSession targetSession;
		if (sessionId != null) {
			targetSession = sessions.stream()
				.filter(s -> s.getId().equals(sessionId))
				.findFirst()
				.orElseThrow(() -> new ResourceNotFoundException(
					"Tracking session #" + sessionId + " not found for Dispatch #" + taskId + "."
				));
		} else {
			targetSession = sessions.get(0);
		}

		int effectiveMax = (maxPoints == null || maxPoints < 10)
			? trackingProperties.getMaxHistoryPoints()
			: Math.min(maxPoints, trackingProperties.getMaxHistoryPoints());

		// Bounded retrieval (capped at 5000 raw rows, then uniformly sampled down to effectiveMax)
		List<TrackingLocation> rawPoints = trackingLocationRepo
			.findByTrackingSessionIdOrderByDeviceRecordedAtAscIdAsc(
				targetSession.getId(),
				PageRequest.of(0, 5000)
			);

		if (rawPoints.size() <= effectiveMax) {
			return rawPoints.stream().map(TrackingSupport::toPointDTO).toList();
		}

		List<TrackingPointDTO> sampled = new ArrayList<>(effectiveMax);
		double step = (double) (rawPoints.size() - 1) / (effectiveMax - 1);
		for (int i = 0; i < effectiveMax - 1; i++) {
			int idx = (int) Math.floor(i * step);
			sampled.add(TrackingSupport.toPointDTO(rawPoints.get(idx)));
		}
		sampled.add(TrackingSupport.toPointDTO(rawPoints.get(rawPoints.size() - 1)));
		return sampled;
	}

	@Override
	@Transactional(readOnly = true)
	public List<TrackingDetailsDTO> getVolunteerActiveSessions(String volunteerEmail) {
		User volunteer = loadActiveUser(volunteerEmail, Role.VOLUNTEER);
		List<TrackingSession> activeSessions = trackingSessionRepo.findActiveByVolunteerId(volunteer.getId());
		List<TrackingDetailsDTO> results = new ArrayList<>();
		for (TrackingSession session : activeSessions) {
			DispatchTask task = session.getDispatchTask();
			if (task != null && TrackingSupport.TRACKABLE_DISPATCH_STATUSES.contains(task.getStatus())) {
				results.add(getDeliveryTrackingDetails(task.getId(), volunteer.getEmail()));
			}
		}
		return results;
	}

	private TrackingSession closeSessionInternal(
			TrackingSession session,
			TrackingStatus finalStatus,
			String reason,
			LocalDateTime now) {
		session.setStatus(finalStatus);
		session.setActiveDispatchTaskId(null);
		session.setEndedAt(now);
		session.setStopReason(reason);
		return trackingSessionRepo.saveAndFlush(session);
	}

	private Map<Long, TrackingSession> loadLatestSessionsByTaskId(List<Long> taskIds) {
		Map<Long, TrackingSession> latestMap = new LinkedHashMap<>();
		if (taskIds == null || taskIds.isEmpty()) {
			return latestMap;
		}
		List<TrackingSession> all = trackingSessionRepo.findByDispatchTaskIdInOrderByStartedAtDescIdDesc(taskIds);
		for (TrackingSession session : all) {
			latestMap.putIfAbsent(session.getDispatchTask().getId(), session);
		}
		return latestMap;
	}

	private User loadActiveUser(String email, Role requiredRole) {
		if (email == null || email.isBlank()) {
			throw new AccessDeniedException("Authenticated user required.");
		}
		User user = userRepo.findByEmail(email.trim().toLowerCase(Locale.ROOT))
			.orElseThrow(() -> new ResourceNotFoundException("User account not found."));
		if (!user.isActive()) {
			throw new AccessDeniedException("This user account has been deactivated.");
		}
		if (requiredRole != null && user.getRole() != requiredRole) {
			throw new AccessDeniedException("This action requires role " + requiredRole.name() + ".");
		}
		return user;
	}

	private void requireOwnedTrackableTask(DispatchTask task, User volunteer, String action) {
		if (task.getVolunteer() == null || !task.getVolunteer().getId().equals(volunteer.getId())) {
			throw new AccessDeniedException("You are not assigned to Dispatch #" + task.getId() + ".");
		}
		if (!TrackingSupport.TRACKABLE_DISPATCH_STATUSES.contains(task.getStatus())) {
			throw new ConflictException(
				"Cannot " + action + " while dispatch status is " + task.getStatus().name() + "."
			);
		}
	}

	private void notifyCoordinatorsTrackingWarning(
			DispatchTask task,
			NotificationType type,
			String title,
			String message,
			String eventKey) {
		if (task.getAllocation() != null && task.getAllocation().getNeed() != null) {
			notificationService.notifyUsers(
				recipientService.getCoordinatorsForArea(task.getAllocation().getNeed().getArea()),
				type,
				NotificationSeverity.WARNING,
				title,
				message,
				DispatchSupport.ENTITY_TYPE_DISPATCH,
				task.getId(),
				eventKey
			);
		}
	}

	private void notifyCoordinatorsTrackingInfo(
			DispatchTask task,
			NotificationType type,
			String title,
			String message,
			String eventKey) {
		if (task.getAllocation() != null && task.getAllocation().getNeed() != null) {
			notificationService.notifyUsers(
				recipientService.getCoordinatorsForArea(task.getAllocation().getNeed().getArea()),
				type,
				NotificationSeverity.INFO,
				title,
				message,
				DispatchSupport.ENTITY_TYPE_DISPATCH,
				task.getId(),
				eventKey
			);
		}
	}
}
