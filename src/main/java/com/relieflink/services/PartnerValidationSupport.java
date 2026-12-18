package com.relieflink.services;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import com.relieflink.dto.AuditEventDTO;
import com.relieflink.dto.PartnerDetailsDTO;
import com.relieflink.dto.PartnerRequest;
import com.relieflink.dto.PartnerResponse;
import com.relieflink.exceptions.BadRequestException;
import com.relieflink.models.PartnerOrganization;
import com.relieflink.models.User;

final class PartnerValidationSupport {

	static final String ENTITY_TYPE_PARTNER = "PartnerOrganization";

	private static final List<String> ALLOWED_TYPES = List.of(
		"NGO",
		"Community Organization",
		"Government Organization",
		"Educational Institution",
		"Healthcare Organization",
		"Private Organization",
		"Other"
	);

	private static final Map<String, String> CANONICAL_TYPE_LOOKUP = ALLOWED_TYPES.stream()
		.collect(Collectors.toUnmodifiableMap(
			type -> type.toLowerCase(Locale.ROOT),
			Function.identity()
		));

	private PartnerValidationSupport() {
	}

	static String normalizeEmail(String email) {
		if (email == null || email.isBlank()) {
			throw new BadRequestException("Authenticated user email is required.");
		}
		return email.trim().toLowerCase(Locale.ROOT);
	}

	static String validateAndNormalizeType(String rawType) {
		if (rawType == null || rawType.isBlank()) {
			throw new BadRequestException("Organization type is required.");
		}
		String canonical = CANONICAL_TYPE_LOOKUP.get(rawType.trim().toLowerCase(Locale.ROOT));
		if (canonical == null) {
			throw new BadRequestException(
				"Invalid organization type. Allowed values: " + String.join(", ", ALLOWED_TYPES) + "."
			);
		}
		return canonical;
	}

	static String validateAndNormalizeContactNumber(String rawContactNumber) {
		if (rawContactNumber == null || rawContactNumber.isBlank()) {
			throw new BadRequestException("Contact number is required.");
		}
		String normalized = rawContactNumber.trim();
		String digitsOnly = normalized.replaceAll("[^0-9]", "");
		if (digitsOnly.length() < 7 || digitsOnly.length() > 15) {
			throw new BadRequestException("Contact number must contain between 7 and 15 digits.");
		}
		return normalized;
	}

	static void validateRequestFields(PartnerRequest request) {
		if (request == null) {
			throw new BadRequestException("Organization request payload is required.");
		}
		validateAndNormalizeType(request.getType());
		validateAndNormalizeContactNumber(request.getContactNumber());
	}

	static PartnerResponse toPartnerResponse(PartnerOrganization org) {
		return new PartnerResponse(
			org.getId(),
			org.getName(),
			org.getType(),
			org.getContactPerson(),
			org.getContactNumber(),
			org.getServiceArea(),
			org.getVerificationStatus(),
			org.getVerificationRemarks(),
			org.getVerifiedAt(),
			org.getCreatedAt(),
			org.getUpdatedAt()
		);
	}

	static PartnerDetailsDTO toPartnerDetailsDTO(PartnerOrganization org, List<AuditEventDTO> history) {
		User verifier = org.getVerifiedBy();
		User owner = org.getUser();
		return new PartnerDetailsDTO(
			org.getId(),
			org.getName(),
			org.getType(),
			org.getContactPerson(),
			org.getContactNumber(),
			org.getServiceArea(),
			org.getVerificationStatus(),
			org.getVerificationRemarks(),
			org.getVerifiedAt(),
			verifier != null ? verifier.getId() : null,
			verifier != null ? verifier.getName() : null,
			verifier != null ? verifier.getEmail() : null,
			owner != null ? owner.getName() : null,
			owner != null ? owner.getEmail() : null,
			org.getCreatedAt(),
			org.getUpdatedAt(),
			history
		);
	}
}
