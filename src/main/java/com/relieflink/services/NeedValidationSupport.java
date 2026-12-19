package com.relieflink.services;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

import com.relieflink.dto.AuditEventDTO;
import com.relieflink.dto.NeedDTO;
import com.relieflink.dto.NeedDetailsDTO;
import com.relieflink.dto.NeedRequest;
import com.relieflink.exceptions.BadRequestException;
import com.relieflink.models.AidNeed;
import com.relieflink.models.MeasurementUnit;
import com.relieflink.models.ResourceCategory;
import com.relieflink.models.User;

final class NeedValidationSupport {

	static final String ENTITY_TYPE_NEED = "AidNeed";

	private static final Set<String> ALLOWED_HOUSEHOLD_BANDS = Set.of(
		"1-2",
		"3-5",
		"6-10",
		"11+",
		"NOT_SPECIFIED"
	);

	private NeedValidationSupport() {
	}

	static String normalizeEmail(String email) {
		if (email == null || email.isBlank()) {
			throw new BadRequestException("Authenticated user email is required.");
		}
		return email.trim().toLowerCase(Locale.ROOT);
	}

	static String validateCategory(String rawCategory) {
		if (rawCategory == null || rawCategory.isBlank()) {
			throw new BadRequestException("Resource category is required.");
		}
		try {
			return ResourceCategory.valueOf(rawCategory.trim().toUpperCase(Locale.ROOT)).name();
		} catch (IllegalArgumentException ex) {
			String allowed = Arrays.stream(ResourceCategory.values())
				.map(Enum::name)
				.collect(Collectors.joining(", "));
			throw new BadRequestException("Invalid resource category. Allowed values: " + allowed + ".");
		}
	}

	static MeasurementUnit validateUnit(String rawUnit) {
		if (rawUnit == null || rawUnit.isBlank()) {
			throw new BadRequestException("Measurement unit is required.");
		}
		try {
			return MeasurementUnit.valueOf(rawUnit.trim().toUpperCase(Locale.ROOT));
		} catch (IllegalArgumentException ex) {
			String allowed = Arrays.stream(MeasurementUnit.values())
				.map(Enum::name)
				.collect(Collectors.joining(", "));
			throw new BadRequestException("Invalid measurement unit. Allowed values: " + allowed + ".");
		}
	}

	static BigDecimal validateQuantity(BigDecimal quantity, MeasurementUnit unit) {
		if (quantity == null || quantity.compareTo(BigDecimal.ZERO) <= 0) {
			throw new BadRequestException("Quantity must be greater than zero.");
		}
		if (!unit.allowsFractional() && quantity.stripTrailingZeros().scale() > 0) {
			throw new BadRequestException(
				"Fractional quantities are not allowed for measurement unit " + unit.name() + "."
			);
		}
		return quantity;
	}

	static String validateHouseholdSizeBand(String rawBand) {
		if (rawBand == null || rawBand.isBlank()) {
			return "NOT_SPECIFIED";
		}
		String normalized = rawBand.trim()
			.replace('\u2013', '-')
			.replace('\u2014', '-')
			.toUpperCase(Locale.ROOT);
		if (!ALLOWED_HOUSEHOLD_BANDS.contains(normalized)) {
			throw new BadRequestException(
				"Invalid household size band. Allowed values: 1-2, 3-5, 6-10, 11+, NOT_SPECIFIED."
			);
		}
		return normalized;
	}

	static void validateFutureDeadline(LocalDateTime validUntil) {
		if (validUntil == null || !validUntil.isAfter(LocalDateTime.now())) {
			throw new BadRequestException("Validity deadline must be in the future.");
		}
	}

	static void validateCreateOrFullUpdate(NeedRequest request) {
		if (request == null) {
			throw new BadRequestException("Need request payload is required.");
		}
		validateCategory(request.getCategory());
		MeasurementUnit unit = validateUnit(request.getUnit());
		validateQuantity(request.getQuantity(), unit);
		if (request.getUrgency() == null) {
			throw new BadRequestException("Urgency level is required.");
		}
		if (request.getArea() == null || request.getArea().isBlank()) {
			throw new BadRequestException("Approximate area is required.");
		}
		validateHouseholdSizeBand(request.getHouseholdSizeBand());
		validateFutureDeadline(request.getValidUntil());
		validateCoordinatePair(request.getDeliveryLatitude(), request.getDeliveryLongitude(), "Delivery");
	}

	static void validateCoordinatePair(BigDecimal lat, BigDecimal lng, String label) {
		if ((lat == null) != (lng == null)) {
			throw new BadRequestException(label + " latitude and longitude must both be provided together.");
		}
		if (lat != null) {
			double latVal = lat.doubleValue();
			double lngVal = lng.doubleValue();
			if (!Double.isFinite(latVal) || latVal < -90.0 || latVal > 90.0) {
				throw new BadRequestException(label + " latitude must be between -90 and 90.");
			}
			if (!Double.isFinite(lngVal) || lngVal < -180.0 || lngVal > 180.0) {
				throw new BadRequestException(label + " longitude must be between -180 and 180.");
			}
		}
	}

	static NeedDTO toNeedDTO(AidNeed need) {
		NeedDTO dto = new NeedDTO(
			need.getId(),
			need.getCategory(),
			need.getQuantity(),
			need.getUnit(),
			need.getUrgency(),
			need.getArea(),
			need.getHouseholdSizeBand(),
			need.getDescription(),
			need.getValidUntil(),
			need.getStatus(),
			need.getCreatedAt(),
			need.getUpdatedAt()
		);
		dto.setDeliveryLatitude(need.getDeliveryLatitude());
		dto.setDeliveryLongitude(need.getDeliveryLongitude());
		return dto;
	}

	static NeedDetailsDTO toNeedDetailsDTO(
			AidNeed need,
			BigDecimal allocatedQty,
			List<AuditEventDTO> history) {
		return toNeedDetailsDTO(need, allocatedQty, BigDecimal.ZERO, history);
	}

	static NeedDetailsDTO toNeedDetailsDTO(
			AidNeed need,
			BigDecimal activeReservedQty,
			BigDecimal verifiedDeliveredQty,
			List<AuditEventDTO> history) {
		BigDecimal safeReserved = activeReservedQty != null ? activeReservedQty : BigDecimal.ZERO;
		BigDecimal safeDelivered = verifiedDeliveredQty != null ? verifiedDeliveredQty : BigDecimal.ZERO;
		BigDecimal committed = safeReserved.add(safeDelivered);
		BigDecimal remainingAllocatable = need.getQuantity().subtract(committed);
		if (remainingAllocatable.compareTo(BigDecimal.ZERO) < 0) {
			remainingAllocatable = BigDecimal.ZERO;
		}
		BigDecimal remainingUnfulfilled = need.getQuantity().subtract(safeDelivered);
		if (remainingUnfulfilled.compareTo(BigDecimal.ZERO) < 0) {
			remainingUnfulfilled = BigDecimal.ZERO;
		}
		String indicator;
		if (committed.compareTo(BigDecimal.ZERO) <= 0) {
			indicator = "NOT_ALLOCATED";
		} else if (committed.compareTo(need.getQuantity()) < 0) {
			indicator = "PARTIALLY_ALLOCATED";
		} else {
			indicator = "FULLY_ALLOCATED";
		}
		User creator = need.getCreatedBy();
		User verifier = need.getVerifiedBy();

		NeedDetailsDTO dto = new NeedDetailsDTO(
			need.getId(),
			need.getCategory(),
			need.getQuantity(),
			need.getUnit(),
			need.getUrgency(),
			need.getArea(),
			need.getHouseholdSizeBand(),
			need.getDescription(),
			need.getValidUntil(),
			need.getStatus(),
			safeReserved,
			safeDelivered,
			remainingAllocatable,
			remainingUnfulfilled,
			indicator,
			creator != null ? creator.getId() : null,
			creator != null ? creator.getName() : null,
			creator != null ? creator.getEmail() : null,
			verifier != null ? verifier.getId() : null,
			verifier != null ? verifier.getName() : null,
			verifier != null ? verifier.getEmail() : null,
			need.getVerifiedAt(),
			need.getVerificationRemarks(),
			need.getCreatedAt(),
			need.getUpdatedAt(),
			history
		);
		dto.setDeliveryLatitude(need.getDeliveryLatitude());
		dto.setDeliveryLongitude(need.getDeliveryLongitude());
		return dto;
	}
}
