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
	private BigDecimal remainingQuantity;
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
}
