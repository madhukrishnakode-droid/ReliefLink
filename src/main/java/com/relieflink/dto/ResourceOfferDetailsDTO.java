package com.relieflink.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.relieflink.models.OfferStatus;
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
public class ResourceOfferDetailsDTO {

	private Long id;
	private Long partnerId;
	private String partnerName;
	private VerificationStatus partnerVerificationStatus;
	private String partnerContactPerson;
	private String partnerContactNumber;
	private String resourceName;
	private String category;
	private BigDecimal quantity;
	private BigDecimal reservedQuantity;
	private BigDecimal deliveredQuantity;
	private BigDecimal remainingQuantity;
	private String unit;
	private String area;
	private String description;
	private LocalDateTime availableFrom;
	private LocalDateTime availableUntil;
	private OfferStatus status;
	private String withdrawalReason;
	private LocalDateTime withdrawnAt;
	private LocalDateTime createdAt;
	private LocalDateTime updatedAt;
	private List<AuditEventDTO> auditHistory;
}
