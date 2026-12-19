package com.relieflink.services;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import com.relieflink.dto.AuditEventDTO;
import com.relieflink.dto.OfferDTO;
import com.relieflink.dto.ResourceOfferDetailsDTO;
import com.relieflink.dto.ResourceOfferRequest;
import com.relieflink.exceptions.BadRequestException;
import com.relieflink.models.MeasurementUnit;
import com.relieflink.models.PartnerOrganization;
import com.relieflink.models.ResourceOffer;

final class OfferValidationSupport {

	static final String ENTITY_TYPE_OFFER = "ResourceOffer";

	private OfferValidationSupport() {
	}

	static void validateRequest(ResourceOfferRequest request) {
		if (request == null) {
			throw new BadRequestException("Resource offer payload is required.");
		}
		if (request.getResourceName() == null || request.getResourceName().isBlank()) {
			throw new BadRequestException("Resource name is required.");
		}
		NeedValidationSupport.validateCategory(request.getCategory());
		MeasurementUnit unit = NeedValidationSupport.validateUnit(request.getUnit());
		NeedValidationSupport.validateQuantity(request.getQuantity(), unit);
		if (request.getArea() == null || request.getArea().isBlank()) {
			throw new BadRequestException("Approximate area is required.");
		}
		validateAvailabilityWindow(request.getAvailableFrom(), request.getAvailableUntil());
		NeedValidationSupport.validateCoordinatePair(request.getPickupLatitude(), request.getPickupLongitude(), "Pickup");
	}

	static void validateAvailabilityWindow(LocalDateTime availableFrom, LocalDateTime availableUntil) {
		if (availableFrom == null) {
			throw new BadRequestException("Availability start date and time is required.");
		}
		if (availableUntil == null) {
			throw new BadRequestException("Availability deadline is required.");
		}
		if (availableFrom.isAfter(availableUntil)) {
			throw new BadRequestException("Availability start cannot be after availability deadline.");
		}
		if (!availableUntil.isAfter(LocalDateTime.now())) {
			throw new BadRequestException("Availability deadline must be in the future.");
		}
	}

	static BigDecimal computeRemaining(BigDecimal totalQty, BigDecimal reservedQty, BigDecimal deliveredQty) {
		BigDecimal committed = reservedQty.add(deliveredQty);
		BigDecimal remaining = totalQty.subtract(committed);
		return remaining.compareTo(BigDecimal.ZERO) < 0 ? BigDecimal.ZERO : remaining;
	}

	static OfferDTO toOfferDTO(
			ResourceOffer offer,
			BigDecimal reservedQty,
			BigDecimal deliveredQty,
			boolean includePartnerInfo) {
		BigDecimal safeReserved = reservedQty != null ? reservedQty : BigDecimal.ZERO;
		BigDecimal safeDelivered = deliveredQty != null ? deliveredQty : BigDecimal.ZERO;
		BigDecimal remaining = computeRemaining(offer.getQuantity(), safeReserved, safeDelivered);
		PartnerOrganization partner = offer.getPartner();

		OfferDTO dto = new OfferDTO(
			offer.getId(),
			includePartnerInfo && partner != null ? partner.getId() : null,
			includePartnerInfo && partner != null ? partner.getName() : null,
			offer.getResourceName(),
			offer.getCategory(),
			offer.getQuantity(),
			safeReserved,
			safeDelivered,
			remaining,
			offer.getUnit(),
			offer.getArea(),
			offer.getDescription(),
			offer.getAvailableFrom(),
			offer.getAvailableUntil(),
			offer.getStatus(),
			offer.getCreatedAt(),
			offer.getUpdatedAt()
		);
		dto.setPickupLatitude(offer.getPickupLatitude());
		dto.setPickupLongitude(offer.getPickupLongitude());
		return dto;
	}

	static ResourceOfferDetailsDTO toDetailsDTO(
			ResourceOffer offer,
			BigDecimal reservedQty,
			BigDecimal deliveredQty,
			List<AuditEventDTO> history,
			boolean includePartnerContact) {
		BigDecimal safeReserved = reservedQty != null ? reservedQty : BigDecimal.ZERO;
		BigDecimal safeDelivered = deliveredQty != null ? deliveredQty : BigDecimal.ZERO;
		BigDecimal remaining = computeRemaining(offer.getQuantity(), safeReserved, safeDelivered);
		PartnerOrganization partner = offer.getPartner();

		ResourceOfferDetailsDTO dto = new ResourceOfferDetailsDTO(
			offer.getId(),
			partner != null ? partner.getId() : null,
			partner != null ? partner.getName() : null,
			partner != null ? partner.getVerificationStatus() : null,
			includePartnerContact && partner != null ? partner.getContactPerson() : null,
			includePartnerContact && partner != null ? partner.getContactNumber() : null,
			offer.getResourceName(),
			offer.getCategory(),
			offer.getQuantity(),
			safeReserved,
			safeDelivered,
			remaining,
			offer.getUnit(),
			offer.getArea(),
			offer.getDescription(),
			offer.getAvailableFrom(),
			offer.getAvailableUntil(),
			offer.getStatus(),
			offer.getWithdrawalReason(),
			offer.getWithdrawnAt(),
			offer.getCreatedAt(),
			offer.getUpdatedAt(),
			history
		);
		dto.setPickupLatitude(offer.getPickupLatitude());
		dto.setPickupLongitude(offer.getPickupLongitude());
		return dto;
	}
}
