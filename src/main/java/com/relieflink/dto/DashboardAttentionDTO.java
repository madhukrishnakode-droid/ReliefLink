package com.relieflink.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class DashboardAttentionDTO {

	private String type;
	private String title;
	private String description;
	private long count;
	private String severity;
	private String targetRoute;
}
