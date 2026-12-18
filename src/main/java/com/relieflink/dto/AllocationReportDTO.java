package com.relieflink.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.relieflink.models.AllocationStatus;
import com.relieflink.models.DeliveryVerificationStatus;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class AllocationReportDTO {

	private Long allocationId;
	private Long needId;
	private Long offerId;
	private Long partnerId;
	private String partnerName;
	private String category;
	private String resourceName;
	private BigDecimal allocatedQuantity;
	private String unit;
	private String deliveryArea;
	private LocalDateTime createdAt;
	private AllocationStatus status;
	private String dispatchStatus;
	private DeliveryVerificationStatus verificationStatus;
	private LocalDateTime verifiedAt;
}
