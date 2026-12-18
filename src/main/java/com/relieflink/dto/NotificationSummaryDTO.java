package com.relieflink.dto;

import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class NotificationSummaryDTO {

	private long unreadCount;
	private long totalCount;
	private List<NotificationDTO> latestNotifications;
}
