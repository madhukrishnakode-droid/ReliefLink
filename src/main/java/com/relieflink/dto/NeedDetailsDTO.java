package com.relieflink.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.relieflink.models.NeedStatus;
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
public class NeedDetailsDTO {

	private Long id;
	private String category;
	private BigDecimal quantity;
	private String unit;
	private UrgencyLevel urgency;
	private String area;
	private String householdSizeBand;
	private String description;
	private LocalDateTime validUntil;
	private NeedStatus status;
	private BigDecimal allocatedQuantity;
	private BigDecimal verifiedDeliveredQuantity;
	private BigDecimal remainingQuantity;
	private BigDecimal remainingUnfulfilledQuantity;
	private String allocationIndicator;
	private Long creatorId;
	private String creatorName;
	private String creatorEmail;
	private Long verifiedById;
	private String verifiedByName;
	private String verifiedByEmail;
	private LocalDateTime verifiedAt;
	private String verificationRemarks;
	private LocalDateTime createdAt;
	private LocalDateTime updatedAt;
	private List<AuditEventDTO> auditHistory;

	public NeedDetailsDTO(
			Long id,
			String category,
			BigDecimal quantity,
			String unit,
			UrgencyLevel urgency,
			String area,
			String householdSizeBand,
			String description,
			LocalDateTime validUntil,
			NeedStatus status,
			BigDecimal allocatedQuantity,
			BigDecimal remainingQuantity,
			Long creatorId,
			String creatorName,
			String creatorEmail,
			Long verifiedById,
			String verifiedByName,
			String verifiedByEmail,
			LocalDateTime verifiedAt,
			String verificationRemarks,
			LocalDateTime createdAt,
			LocalDateTime updatedAt,
			List<AuditEventDTO> auditHistory) {
		this(
			id, category, quantity, unit, urgency, area, householdSizeBand, description, validUntil, status,
			allocatedQuantity, BigDecimal.ZERO, remainingQuantity, quantity, "NOT_ALLOCATED",
			creatorId, creatorName, creatorEmail, verifiedById, verifiedByName, verifiedByEmail,
			verifiedAt, verificationRemarks, createdAt, updatedAt, auditHistory
		);
	}
}
