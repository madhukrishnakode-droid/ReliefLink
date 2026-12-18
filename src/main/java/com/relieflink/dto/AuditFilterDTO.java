package com.relieflink.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class AuditFilterDTO {

	private Long actorId;
	private String actorRole;
	private String action;
	private String entityType;
	private Long entityId;
	private String source;
	private String fromDate;
	private String toDate;
	private String search;
}
