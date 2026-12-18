package com.relieflink.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.relieflink.models.AllocationStatus;
import com.relieflink.models.DeliveryVerificationStatus;
import com.relieflink.models.NeedStatus;
import com.relieflink.models.OfferStatus;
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
public class AllocationResponse {

	private Long id;
	private Long needId;
	private String needCategory;
	private UrgencyLevel needUrgency;
	private String needArea;
	private NeedStatus needStatus;
	private String needHouseholdSizeBand;
	private LocalDateTime needValidUntil;

	private Long offerId;
	private String resourceName;
	private String offerCategory;
	private String offerArea;
	private OfferStatus offerStatus;
	private Long partnerId;
	private String partnerName;

	private BigDecimal allocatedQty;
	private String unit;
	private AllocationStatus status;
	private boolean crossArea;
	private boolean hasDispatchTask;
	private Long dispatchId;
	private String dispatchStatus;
	private LocalDateTime plannedPickupAt;
	private DeliveryVerificationStatus verificationStatus;

	private String requestId;
	private String createdByName;
	private String createdByEmail;
	private String cancellationReason;
	private LocalDateTime cancelledAt;
	private LocalDateTime createdAt;
	private LocalDateTime updatedAt;
}
