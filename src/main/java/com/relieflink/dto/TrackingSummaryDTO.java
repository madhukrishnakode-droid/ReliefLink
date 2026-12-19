package com.relieflink.dto;

import java.math.BigDecimal;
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
public class TrackingSummaryDTO {

	private Long dispatchTaskId;
	private String deliveryReference;
	private String category;
	private String deliveryArea;
	private DispatchStatus deliveryStatus;
	private TrackingStatus trackingStatus;
	private String signalFreshness;
	private boolean trackingAvailable;
	private boolean authorizedForPreciseTracking;
	private boolean inProgress;
	private LocalDateTime lastUpdatedAt;

	// Only populated when authorizedForPreciseTracking is true
	private Long trackingSessionId;
	private String resourceName;
	private BigDecimal allocatedQty;
	private String unit;
	private String pickupArea;
	private String partnerName;
	private String volunteerName;
	private Double totalDistanceMeters;
	private LocalDateTime startedAt;
	private LocalDateTime endedAt;
}
