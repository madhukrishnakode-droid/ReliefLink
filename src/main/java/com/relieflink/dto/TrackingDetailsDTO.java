package com.relieflink.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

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
public class TrackingDetailsDTO {

	private Long dispatchTaskId;
	private String deliveryReference;
	private DispatchStatus deliveryStatus;
	private TrackingStatus trackingStatus;
	private String signalFreshness;
	private boolean trackingAvailable;
	private boolean authorizedForPreciseTracking;
	private boolean canTransmit;
	private String category;
	private String deliveryArea;
	private boolean inProgress;

	private LocalDateTime assignedAt;
	private LocalDateTime acceptedAt;
	private LocalDateTime trackingStartedAt;
	private LocalDateTime pickedUpAt;
	private LocalDateTime deliveredAt;
	private LocalDateTime confirmedAt;
	private LocalDateTime lastUpdatedAt;
	private LocalDateTime trackingEndedAt;
	private String stopReason;

	// Only populated when authorizedForPreciseTracking is true
	private Long trackingSessionId;
	private String resourceName;
	private BigDecimal allocatedQty;
	private String unit;
	private String pickupArea;
	private Double pickupLatitude;
	private Double pickupLongitude;
	private Double deliveryLatitude;
	private Double deliveryLongitude;
	private Long partnerId;
	private String partnerName;
	private Long volunteerId;
	private String volunteerName;
	private Double latitude;
	private Double longitude;
	private Double accuracy;
	private Double speed;
	private Double heading;
	private LocalDateTime lastRecordedAt;
	private Double totalDistanceMeters;
	private Integer pointCount;
	private Integer updateIntervalSeconds;
	private Integer stationaryHeartbeatSeconds;
	private Double minimumMovementMeters;
	private Integer delayedThresholdSeconds;
	private Integer signalLostThresholdSeconds;
	private List<TrackingSessionHistoryDTO> sessions;
}
