package com.relieflink.dto;

import java.time.LocalDateTime;

import com.relieflink.models.NotificationSeverity;
import com.relieflink.models.NotificationType;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class NotificationDTO {

	private Long id;
	private NotificationType type;
	private String title;
	private String message;
	private NotificationSeverity severity;
	private String entityType;
	private Long entityId;
	private boolean isRead;
	private LocalDateTime createdAt;
	private LocalDateTime readAt;
}
