package com.relieflink.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.relieflink.models.AllocationStatus;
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
public class EligibleAllocationDTO {

	private Long allocationId;
	private Long needId;
	private Long offerId;
	private String resourceName;
	private String category;
	private BigDecimal allocatedQty;
	private String unit;
	private Long partnerId;
	private String partnerName;
	private String pickupArea;
	private String deliveryArea;
	private UrgencyLevel needUrgency;
	private LocalDateTime needValidUntil;
	private LocalDateTime offerAvailableFrom;
	private LocalDateTime offerAvailableUntil;
	private AllocationStatus allocationStatus;
	private Long cancelledDispatchTaskId;
}
