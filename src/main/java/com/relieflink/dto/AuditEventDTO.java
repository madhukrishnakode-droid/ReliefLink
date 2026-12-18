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
	private String actorName;
	private String actorEmail;
	private String action;
	private String description;
	private LocalDateTime createdAt;
}
