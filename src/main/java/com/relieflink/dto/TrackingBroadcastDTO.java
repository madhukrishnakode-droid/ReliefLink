package com.relieflink.dto;

import java.time.LocalDateTime;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.relieflink.models.DispatchStatus;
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
public class TrackingBroadcastDTO {

	private Long dispatchTaskId;
	private Long trackingSessionId;
	private DispatchStatus deliveryStatus;
	private TrackingStatus trackingStatus;
	private String signalFreshness;
	private Double latitude;
	private Double longitude;
	private Double accuracy;
	private Double speed;
	private Double heading;
	private LocalDateTime recordedAt;
	private LocalDateTime receivedAt;
	private Double totalDistanceMeters;
	private LocalDateTime lastUpdatedAt;
	private String stopReason;
	private boolean sessionActive;
}
