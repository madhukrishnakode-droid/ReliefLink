package com.relieflink.controllers;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.relieflink.dto.PagedResponse;
import com.relieflink.dto.TrackingBroadcastDTO;
import com.relieflink.dto.TrackingDetailsDTO;
import com.relieflink.dto.TrackingPointDTO;
import com.relieflink.dto.TrackingSummaryDTO;
import com.relieflink.models.DispatchStatus;
import com.relieflink.services.TrackingSessionService;

@RestController
@RequestMapping("/api/tracking/deliveries")
public class TrackingController {

	@Autowired
	private TrackingSessionService trackingSessionService;

	@GetMapping
	public ResponseEntity<PagedResponse<TrackingSummaryDTO>> getDeliveries(
			Authentication authentication,
			@RequestParam(required = false) String search,
			@RequestParam(required = false) DispatchStatus status,
			@RequestParam(required = false) String area,
			@RequestParam(required = false) Boolean inProgress,
			@RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "10") int size) {
		return ResponseEntity.ok()
			.cacheControl(CacheControl.noStore())
			.body(trackingSessionService.getDeliveries(
				authentication.getName(),
				search,
				status,
				area,
				inProgress,
				page,
				size
			));
	}

	@GetMapping("/{taskId}")
	public ResponseEntity<TrackingDetailsDTO> getDeliveryDetails(
			Authentication authentication,
			@PathVariable Long taskId) {
		return ResponseEntity.ok()
			.cacheControl(CacheControl.noStore())
			.body(trackingSessionService.getDeliveryTrackingDetails(taskId, authentication.getName()));
	}

	@GetMapping("/{taskId}/location")
	public ResponseEntity<TrackingBroadcastDTO> getLatestLocation(
			Authentication authentication,
			@PathVariable Long taskId) {
		return ResponseEntity.ok()
			.cacheControl(CacheControl.noStore())
			.body(trackingSessionService.getLatestLocation(taskId, authentication.getName()));
	}

	@GetMapping("/{taskId}/history")
	public ResponseEntity<List<TrackingPointDTO>> getRouteHistory(
			Authentication authentication,
			@PathVariable Long taskId,
			@RequestParam(required = false) Long sessionId,
			@RequestParam(required = false) Integer maxPoints) {
		return ResponseEntity.ok()
			.cacheControl(CacheControl.noStore())
			.body(trackingSessionService.getRouteHistory(
				taskId,
				authentication.getName(),
				sessionId,
				maxPoints
			));
	}
}
