package com.relieflink.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.relieflink.models.NeedStatus;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ContributionDTO {

	private Long allocationId;
	private Long offerId;
	private Long needId;
	private Long dispatchId;
	private String resourceName;
	private String category;
	private BigDecimal verifiedDeliveredQty;
	private String unit;
	private String area;
	private LocalDateTime deliveredAt;
	private LocalDateTime confirmedAt;
	private String verificationMethod;
}
