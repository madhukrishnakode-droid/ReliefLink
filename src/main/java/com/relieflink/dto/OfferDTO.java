package com.relieflink.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.relieflink.models.OfferStatus;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class OfferDTO {

	private Long id;
	private Long partnerId;
	private String partnerName;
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
	private LocalDateTime createdAt;
	private LocalDateTime updatedAt;
}
