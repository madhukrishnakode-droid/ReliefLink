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
public class AuditEventDTO {

	private Long id;
	private Long actorId;
	private String actorName;
	private String actorEmail;
	private String actorRole;
	private String source;
	private String entityType;
	private Long entityId;
	private String action;
	private String description;
	private LocalDateTime createdAt;

	public AuditEventDTO(
			Long id,
			String actorName,
			String actorEmail,
			String action,
			String description,
			LocalDateTime createdAt) {
		this.id = id;
		this.actorName = actorName;
		this.actorEmail = actorEmail;
		this.action = action;
		this.description = description;
		this.createdAt = createdAt;
	}
}
