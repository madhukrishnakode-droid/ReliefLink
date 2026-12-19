package com.relieflink.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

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
public class NeedDTO {

	private Long id;
	private String category;
	private BigDecimal quantity;
	private String unit;
	private UrgencyLevel urgency;
	private String area;
	private BigDecimal deliveryLatitude;
	private BigDecimal deliveryLongitude;
	private String householdSizeBand;
	private String description;
	private LocalDateTime validUntil;
	private NeedStatus status;
	private LocalDateTime createdAt;
	private LocalDateTime updatedAt;

	public NeedDTO(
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
			LocalDateTime createdAt,
			LocalDateTime updatedAt) {
		this.id = id;
		this.category = category;
		this.quantity = quantity;
		this.unit = unit;
		this.urgency = urgency;
		this.area = area;
		this.householdSizeBand = householdSizeBand;
		this.description = description;
		this.validUntil = validUntil;
		this.status = status;
		this.createdAt = createdAt;
		this.updatedAt = updatedAt;
	}
}
