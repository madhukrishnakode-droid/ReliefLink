package com.relieflink.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.relieflink.models.AllocationStatus;
import com.relieflink.models.DispatchStatus;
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
public class DispatchDetailsDTO {

	private Long id;
	private DispatchStatus status;
	private boolean overdue;
	private String remarks;

	private Long allocationId;
	private AllocationStatus allocationStatus;
	private BigDecimal allocatedQty;
	private String unit;

	private Long needId;
	private String needCategory;
	private UrgencyLevel needUrgency;
	private String deliveryArea;
	private String needHouseholdSizeBand;
	private LocalDateTime needValidUntil;
	private NeedStatus needStatus;

	private Long offerId;
	private String resourceName;
	private String offerCategory;
	private String pickupArea;
	private LocalDateTime offerAvailableFrom;
	private LocalDateTime offerAvailableUntil;
	private OfferStatus offerStatus;

	private Long partnerId;
	private String partnerName;
	private VerificationStatus partnerVerificationStatus;
	private String partnerContactPerson;
	private String partnerContactNumber;

	private Long volunteerId;
	private String volunteerName;
	private String volunteerEmail;

	private Long assignedById;
	private String assignedByName;
	private String assignedByEmail;
	private LocalDateTime assignedAt;

	private LocalDateTime plannedPickupAt;
	private LocalDateTime plannedDeliveryAt;
	private LocalDateTime acceptedAt;
	private LocalDateTime declinedAt;
	private String declineReason;
	private LocalDateTime pickedUpAt;
	private LocalDateTime deliveredAt;

	private Long cancelledById;
	private String cancelledByName;
	private LocalDateTime cancelledAt;
	private String cancellationReason;

	private LocalDateTime createdAt;
	private LocalDateTime updatedAt;
	private List<AuditEventDTO> auditHistory;
}
