package com.relieflink.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.relieflink.models.AllocationStatus;
import com.relieflink.models.DeliveryDiscrepancyType;
import com.relieflink.models.DeliveryVerificationStatus;
import com.relieflink.models.DispatchStatus;
import com.relieflink.models.NeedStatus;
import com.relieflink.models.OfferStatus;
import com.relieflink.models.TrackingStatus;
import com.relieflink.models.UrgencyLevel;
import com.relieflink.models.VerificationMethod;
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
	private Long trackingSessionId;
	private TrackingStatus trackingStatus;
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
	private BigDecimal deliveryLatitude;
	private BigDecimal deliveryLongitude;
	private String needHouseholdSizeBand;
	private LocalDateTime needValidUntil;
	private NeedStatus needStatus;

	private Long offerId;
	private String resourceName;
	private String offerCategory;
	private String pickupArea;
	private BigDecimal pickupLatitude;
	private BigDecimal pickupLongitude;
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
	private String pickupRemarks;
	private LocalDateTime deliveredAt;
	private BigDecimal reportedDeliveredQty;
	private String deliveryRemarks;
	private boolean hasDiscrepancy;
	private boolean discrepancyResolved;
	private DeliveryDiscrepancyType discrepancyType;
	private BigDecimal discrepancyActualQty;
	private String discrepancyRemarks;
	private LocalDateTime discrepancyReportedAt;

	private DeliveryVerificationStatus verificationStatus;
	private VerificationMethod verificationMethod;
	private boolean hasActiveAcknowledgementCode;
	private LocalDateTime acknowledgementIssuedAt;
	private LocalDateTime acknowledgementExpiresAt;
	private LocalDateTime acknowledgementUsedAt;
	private int acknowledgementAttemptCount;
	private String proofUrl;
	private String evidenceFileName;
	private String acknowledgementNotes;
	private String proofRemarks;
	private String reviewRequestReason;
	private String submittedByName;
	private LocalDateTime submittedAt;
	private String reviewedByName;
	private LocalDateTime reviewedAt;
	private String rejectionReason;
	private String reviewRemarks;
	private String confirmedByName;
	private LocalDateTime confirmedAt;

	private Long cancelledById;
	private String cancelledByName;
	private LocalDateTime cancelledAt;
	private String cancellationReason;

	private LocalDateTime createdAt;
	private LocalDateTime updatedAt;
	private List<AuditEventDTO> auditHistory;
}
