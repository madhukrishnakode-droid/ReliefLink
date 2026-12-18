package com.relieflink.controllers;

import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.relieflink.dto.NotificationDTO;
import com.relieflink.dto.NotificationReadResponseDTO;
import com.relieflink.dto.NotificationSummaryDTO;
import com.relieflink.dto.PagedResponse;
import com.relieflink.services.NotificationService;

@RestController
@RequestMapping("/api/notifications")
@PreAuthorize("isAuthenticated()")
public class NotificationController {

	@Autowired
	private NotificationService notificationService;

	@GetMapping
	public ResponseEntity<PagedResponse<NotificationDTO>> getNotifications(
			Authentication authentication,
			@RequestParam(required = false) String read,
			@RequestParam(required = false) String type,
			@RequestParam(required = false) String severity,
			@RequestParam(required = false) String fromDate,
			@RequestParam(required = false) String toDate,
			@RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "20") int size) {
		return ResponseEntity.ok(
			notificationService.getNotifications(
				authentication.getName(),
				read,
				type,
				severity,
				fromDate,
				toDate,
				page,
				size
			)
		);
	}

	@GetMapping("/summary")
	public ResponseEntity<NotificationSummaryDTO> getSummary(Authentication authentication) {
		return ResponseEntity.ok(notificationService.getSummary(authentication.getName()));
	}

	@GetMapping("/unread-count")
	public ResponseEntity<Map<String, Long>> getUnreadCount(Authentication authentication) {
		return ResponseEntity.ok(Map.of("unreadCount", notificationService.getUnreadCount(authentication.getName())));
	}

	@GetMapping("/{id}")
	public ResponseEntity<NotificationDTO> getNotificationById(
			Authentication authentication,
			@PathVariable Long id) {
		return ResponseEntity.ok(notificationService.getNotificationById(authentication.getName(), id));
	}

	@PatchMapping("/{id}/read")
	public ResponseEntity<NotificationReadResponseDTO> markAsRead(
			Authentication authentication,
			@PathVariable Long id) {
		return ResponseEntity.ok(notificationService.markAsRead(authentication.getName(), id));
	}

	@PatchMapping("/read-all")
	public ResponseEntity<NotificationReadResponseDTO> markAllAsRead(Authentication authentication) {
		return ResponseEntity.ok(notificationService.markAllAsRead(authentication.getName()));
	}
}
