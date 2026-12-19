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
	private BigDecimal pickupLatitude;
	private BigDecimal pickupLongitude;
	private String description;
	private LocalDateTime availableFrom;
	private LocalDateTime availableUntil;
	private OfferStatus status;
	private String withdrawalReason;
	private LocalDateTime withdrawnAt;
	private LocalDateTime createdAt;
	private LocalDateTime updatedAt;
	private List<AuditEventDTO> auditHistory;

	public ResourceOfferDetailsDTO(
			Long id,
			Long partnerId,
			String partnerName,
			VerificationStatus partnerVerificationStatus,
			String partnerContactPerson,
			String partnerContactNumber,
			String resourceName,
			String category,
			BigDecimal quantity,
			BigDecimal reservedQuantity,
			BigDecimal deliveredQuantity,
			BigDecimal remainingQuantity,
			String unit,
			String area,
			String description,
			LocalDateTime availableFrom,
			LocalDateTime availableUntil,
			OfferStatus status,
			String withdrawalReason,
			LocalDateTime withdrawnAt,
			LocalDateTime createdAt,
			LocalDateTime updatedAt,
			List<AuditEventDTO> auditHistory) {
		this.id = id;
		this.partnerId = partnerId;
		this.partnerName = partnerName;
		this.partnerVerificationStatus = partnerVerificationStatus;
		this.partnerContactPerson = partnerContactPerson;
		this.partnerContactNumber = partnerContactNumber;
		this.resourceName = resourceName;
		this.category = category;
		this.quantity = quantity;
		this.reservedQuantity = reservedQuantity;
		this.deliveredQuantity = deliveredQuantity;
		this.remainingQuantity = remainingQuantity;
		this.unit = unit;
		this.area = area;
		this.description = description;
		this.availableFrom = availableFrom;
		this.availableUntil = availableUntil;
		this.status = status;
		this.withdrawalReason = withdrawalReason;
		this.withdrawnAt = withdrawnAt;
		this.createdAt = createdAt;
		this.updatedAt = updatedAt;
		this.auditHistory = auditHistory;
	}
}
