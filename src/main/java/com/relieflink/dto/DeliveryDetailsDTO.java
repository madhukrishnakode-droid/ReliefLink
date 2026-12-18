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
import com.relieflink.models.UrgencyLevel;
import com.relieflink.models.VerificationMethod;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class DeliveryDetailsDTO {

	private Long dispatchId;
	private DispatchStatus dispatchStatus;
	private DeliveryVerificationStatus verificationStatus;
	private VerificationMethod verificationMethod;
	private boolean overdue;
	private boolean lateDelivery;

	private Long allocationId;
	private AllocationStatus allocationStatus;
	private BigDecimal allocatedQty;
	private BigDecimal reportedDeliveredQty;
	private String unit;

	private Long needId;
	private String needCategory;
	private UrgencyLevel needUrgency;
	private String deliveryArea;
	private LocalDateTime needValidUntil;
	private NeedStatus needStatus;
	private FulfilmentSummaryDTO needFulfilment;

	private Long offerId;
	private String resourceName;
	private String pickupArea;
	private OfferStatus offerStatus;

	private Long partnerId;
	private String partnerName;

	private Long volunteerId;
	private String volunteerName;
	private String volunteerEmail;

	private LocalDateTime plannedPickupAt;
	private LocalDateTime plannedDeliveryAt;
	private LocalDateTime pickedUpAt;
	private String pickupRemarks;
	private LocalDateTime deliveredAt;
	private String deliveryRemarks;

	private boolean hasDiscrepancy;
	private boolean discrepancyResolved;
	private DeliveryDiscrepancyType discrepancyType;
	private BigDecimal discrepancyActualQty;
	private String discrepancyRemarks;
	private LocalDateTime discrepancyReportedAt;

	private boolean hasEvidence;
	private String proofUrl;
	private String evidenceFileName;
	private String evidenceContentType;
	private String proofRemarks;
	private String acknowledgementNotes;
	private String reviewRequestReason;
	private String submittedByName;
	private LocalDateTime submittedAt;

	private LocalDateTime acknowledgementIssuedAt;
	private LocalDateTime acknowledgementExpiresAt;
	private LocalDateTime acknowledgementUsedAt;
	private int acknowledgementAttemptCount;
	private int acknowledgementGenerationCount;
	private boolean hasActiveAcknowledgementCode;

	private String reviewedByName;
	private LocalDateTime reviewedAt;
	private String rejectionReason;
	private String reviewRemarks;

	private String confirmedByName;
	private LocalDateTime confirmedAt;

	private List<AuditEventDTO> dispatchAuditHistory;
	private List<AuditEventDTO> deliveryProofAuditHistory;
}
