package com.relieflink.controllers;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.relieflink.dto.LocationUpdateRequest;
import com.relieflink.dto.TrackingActionRequest;
import com.relieflink.dto.TrackingBroadcastDTO;
import com.relieflink.dto.TrackingDetailsDTO;
import com.relieflink.services.LocationTrackingService;
import com.relieflink.services.TrackingSessionService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/volunteer")
@PreAuthorize("hasRole('VOLUNTEER')")
public class VolunteerTrackingController {

	@Autowired
	private LocationTrackingService locationTrackingService;

	@Autowired
	private TrackingSessionService trackingSessionService;

	@GetMapping("/tracking/sessions")
	public ResponseEntity<List<TrackingDetailsDTO>> getActiveSessions(Authentication authentication) {
		return ResponseEntity.ok()
			.cacheControl(CacheControl.noStore())
			.body(trackingSessionService.getVolunteerActiveSessions(authentication.getName()));
	}

	@PostMapping("/tasks/{taskId}/tracking/location")
	public ResponseEntity<TrackingBroadcastDTO> submitLocation(
			Authentication authentication,
			@PathVariable Long taskId,
			@Valid @RequestBody LocationUpdateRequest request) {
		return ResponseEntity.ok()
			.cacheControl(CacheControl.noStore())
			.body(locationTrackingService.submitLocation(taskId, authentication.getName(), request));
	}

	@PostMapping("/tasks/{taskId}/tracking/pause")
	public ResponseEntity<TrackingBroadcastDTO> pauseTracking(
			Authentication authentication,
			@PathVariable Long taskId,
			@Valid @RequestBody(required = false) TrackingActionRequest request) {
		String reason = request != null ? request.getReason() : null;
		return ResponseEntity.ok(
			trackingSessionService.pauseTracking(taskId, authentication.getName(), reason)
		);
	}

	@PostMapping("/tasks/{taskId}/tracking/resume")
	public ResponseEntity<TrackingBroadcastDTO> resumeTracking(
			Authentication authentication,
			@PathVariable Long taskId) {
		return ResponseEntity.ok(
			trackingSessionService.resumeTracking(taskId, authentication.getName())
		);
	}

	@PostMapping("/tasks/{taskId}/tracking/permission-unavailable")
	public ResponseEntity<TrackingBroadcastDTO> reportPermissionUnavailable(
			Authentication authentication,
			@PathVariable Long taskId,
			@Valid @RequestBody(required = false) TrackingActionRequest request) {
		String reason = request != null ? request.getReason() : null;
		return ResponseEntity.ok(
			trackingSessionService.reportPermissionUnavailable(taskId, authentication.getName(), reason)
		);
	}

	@PostMapping("/tasks/{taskId}/tracking/heartbeat")
	public ResponseEntity<TrackingBroadcastDTO> heartbeat(
			Authentication authentication,
			@PathVariable Long taskId) {
		return ResponseEntity.ok(
			trackingSessionService.heartbeat(taskId, authentication.getName())
		);
	}
}
