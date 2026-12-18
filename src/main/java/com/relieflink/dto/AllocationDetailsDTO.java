package com.relieflink.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.relieflink.models.AllocationStatus;
import com.relieflink.models.NeedStatus;
import com.relieflink.models.OfferStatus;
import com.relieflink.models.UrgencyLevel;
import com.relieflink.models.VerificationStatus;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class AllocationDetailsDTO {

	private Long id;
	private BigDecimal allocatedQty;
	private String unit;
	private AllocationStatus status;
	private boolean crossArea;
	private String requestId;

	private Long needId;
	private String needCategory;
	private UrgencyLevel needUrgency;
	private String needArea;
	private String needHouseholdSizeBand;
	private String needDescription;
	private LocalDateTime needValidUntil;
	private NeedStatus needStatus;
	private QuantitySummaryDTO needQuantities;

	private Long offerId;
	private String resourceName;
	private String offerCategory;
	private String offerArea;
	private String offerDescription;
	private LocalDateTime offerAvailableFrom;
	private LocalDateTime offerAvailableUntil;
	private OfferStatus offerStatus;
	private QuantitySummaryDTO offerQuantities;

	private Long partnerId;
	private String partnerName;
	private VerificationStatus partnerVerificationStatus;
	private String partnerContactPerson;
	private String partnerContactNumber;

	private boolean hasDispatchTask;
	private Long dispatchTaskId;
	private String dispatchStatus;

	private Long createdById;
	private String createdByName;
	private String createdByEmail;

	private Long cancelledById;
	private String cancelledByName;
	private LocalDateTime cancelledAt;
	private String cancellationReason;

	private LocalDateTime createdAt;
	private LocalDateTime updatedAt;
	private List<AuditEventDTO> auditHistory;
}
