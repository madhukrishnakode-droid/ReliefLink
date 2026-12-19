package com.relieflink.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.relieflink.models.DeliveryVerificationStatus;
import com.relieflink.models.DispatchStatus;
import com.relieflink.models.UrgencyLevel;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class DispatchResponse {

	private Long id;
	private Long allocationId;
	private Long needId;
	private Long offerId;
	private Long volunteerId;
	private String volunteerName;
	private String resourceName;
	private String category;
	private BigDecimal allocatedQty;
	private String unit;
	private Long partnerId;
	private String partnerName;
	private String pickupArea;
	private BigDecimal pickupLatitude;
	private BigDecimal pickupLongitude;
	private String deliveryArea;
	private BigDecimal deliveryLatitude;
	private BigDecimal deliveryLongitude;
	private UrgencyLevel needUrgency;
	private LocalDateTime plannedPickupAt;
	private LocalDateTime plannedDeliveryAt;
	private DispatchStatus status;
	private boolean overdue;
	private LocalDateTime assignedAt;
	private LocalDateTime acceptedAt;
	private LocalDateTime pickedUpAt;
	private LocalDateTime deliveredAt;
	private BigDecimal reportedDeliveredQty;
	private DeliveryVerificationStatus verificationStatus;
	private boolean hasDiscrepancy;
	private LocalDateTime confirmedAt;
	private LocalDateTime createdAt;
	private LocalDateTime updatedAt;
}
