package com.relieflink.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.relieflink.models.DeliveryVerificationStatus;
import com.relieflink.models.DispatchStatus;
import com.relieflink.models.VerificationMethod;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class DeliveryPerformanceDTO {

	private Long dispatchId;
	private Long allocationId;
	private String resourceName;
	private String category;
	private String partnerName;
	private String volunteerName;
	private BigDecimal allocatedQuantity;
	private BigDecimal reportedDeliveredQuantity;
	private BigDecimal verifiedDeliveredQuantity;
	private String unit;
	private String deliveryArea;
	private LocalDateTime plannedPickupAt;
	private LocalDateTime actualPickupAt;
	private LocalDateTime plannedDeliveryAt;
	private LocalDateTime actualDeliveryAt;
	private LocalDateTime verificationTimestamp;
	private DispatchStatus dispatchStatus;
	private DeliveryVerificationStatus verificationStatus;
	private VerificationMethod verificationMethod;
	private Boolean onTime;
	private boolean overdue;
	private BigDecimal deliveryDelayHours;
	private BigDecimal verificationDelayHours;
	private BigDecimal pendingVerificationAgeHours;
	private boolean hasDiscrepancy;
	private boolean unresolvedDiscrepancy;
	private boolean invalidTimestampSequence;
}
