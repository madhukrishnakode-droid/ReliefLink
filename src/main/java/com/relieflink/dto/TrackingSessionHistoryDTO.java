package com.relieflink.dto;

import java.time.LocalDateTime;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.relieflink.models.TrackingStatus;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class TrackingSessionHistoryDTO {

	private Long sessionId;
	private String volunteerName;
	private TrackingStatus status;
	private LocalDateTime startedAt;
	private LocalDateTime endedAt;
	private Double totalDistanceMeters;
	private Integer pointCount;
	private String stopReason;
}
