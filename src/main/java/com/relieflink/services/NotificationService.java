package com.relieflink.services;

import java.util.Collection;

import com.relieflink.dto.NotificationDTO;
import com.relieflink.dto.NotificationReadResponseDTO;
import com.relieflink.dto.NotificationSummaryDTO;
import com.relieflink.dto.PagedResponse;
import com.relieflink.models.NotificationSeverity;
import com.relieflink.models.NotificationType;
import com.relieflink.models.User;

public interface NotificationService {

	void notifyUser(
		User recipient,
		NotificationType type,
		NotificationSeverity severity,
		String title,
		String message,
		String entityType,
		Long entityId,
		String eventKey
	);

	void notifyUsers(
		Collection<User> recipients,
		NotificationType type,
		NotificationSeverity severity,
		String title,
		String message,
		String entityType,
		Long entityId,
		String eventKey
	);

	boolean tryCreateReminderNotification(
		User recipient,
		NotificationType type,
		NotificationSeverity severity,
		String title,
		String message,
		String entityType,
		Long entityId,
		String eventKey
	);

	PagedResponse<NotificationDTO> getNotifications(
		String userEmail,
		String readStatus,
		String type,
		String severity,
		String fromDate,
		String toDate,
		int page,
		int size
	);

	NotificationSummaryDTO getSummary(String userEmail);

	long getUnreadCount(String userEmail);

	NotificationDTO getNotificationById(String userEmail, Long notificationId);

	NotificationReadResponseDTO markAsRead(String userEmail, Long notificationId);

	NotificationReadResponseDTO markAllAsRead(String userEmail);
}
