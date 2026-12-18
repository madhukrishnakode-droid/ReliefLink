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
	private String householdSizeBand;
	private String description;
	private LocalDateTime validUntil;
	private NeedStatus status;
	private LocalDateTime createdAt;
	private LocalDateTime updatedAt;
}
