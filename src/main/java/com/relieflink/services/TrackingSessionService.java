package com.relieflink.services;

import java.time.LocalDateTime;
import java.util.List;

import com.relieflink.dto.PagedResponse;
import com.relieflink.dto.TrackingBroadcastDTO;
import com.relieflink.dto.TrackingDetailsDTO;
import com.relieflink.dto.TrackingPointDTO;
import com.relieflink.dto.TrackingSummaryDTO;
import com.relieflink.models.DispatchStatus;
import com.relieflink.models.DispatchTask;
import com.relieflink.models.TrackingSession;
import com.relieflink.models.User;

public interface TrackingSessionService {

	TrackingSession startSessionOnAccept(DispatchTask task, User volunteer, LocalDateTime now);

	void notifyPhaseUpdated(DispatchTask task, LocalDateTime now);

	void completeSessionOnDelivery(DispatchTask task, User volunteer, LocalDateTime now);

	void cancelSession(DispatchTask task, User actor, String reason, LocalDateTime now);

	void closeSessionForReassignment(
		DispatchTask task,
		User actor,
		User previousVolunteer,
		String reason,
		LocalDateTime now
	);

	TrackingBroadcastDTO pauseTracking(Long taskId, String volunteerEmail, String reason);

	TrackingBroadcastDTO resumeTracking(Long taskId, String volunteerEmail);

	TrackingBroadcastDTO reportPermissionUnavailable(Long taskId, String volunteerEmail, String reason);

	TrackingBroadcastDTO heartbeat(Long taskId, String volunteerEmail);

	PagedResponse<TrackingSummaryDTO> getDeliveries(
		String userEmail,
		String search,
		DispatchStatus status,
		String area,
		Boolean inProgress,
		int page,
		int size
	);

	TrackingDetailsDTO getDeliveryTrackingDetails(Long taskId, String userEmail);

	TrackingBroadcastDTO getLatestLocation(Long taskId, String userEmail);

	List<TrackingPointDTO> getRouteHistory(Long taskId, String userEmail, Long sessionId, Integer maxPoints);

	List<TrackingDetailsDTO> getVolunteerActiveSessions(String volunteerEmail);
}
