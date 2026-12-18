package com.relieflink.dto;

import java.time.LocalDateTime;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class DashboardActivityDTO {

	private String entityType;
	private Long entityId;
	private String action;
	private String description;
	private String authorizedActorName;
	private LocalDateTime createdAt;
}
