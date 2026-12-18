package com.relieflink.services;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.Comparator;
import java.util.Locale;
import java.util.Set;

import org.springframework.data.domain.Sort;

import com.relieflink.dto.ReportFilterDTO;
import com.relieflink.exceptions.BadRequestException;
import com.relieflink.models.AllocationStatus;
import com.relieflink.models.DeliveryVerificationStatus;
import com.relieflink.models.DispatchStatus;
import com.relieflink.models.NeedStatus;
import com.relieflink.models.OfferStatus;
import com.relieflink.models.UrgencyLevel;
import com.relieflink.models.VerificationMethod;
import com.relieflink.models.VerificationStatus;

final class ReportValidationSupport {

	static final int DEFAULT_PAGE_SIZE = 20;
	static final int MAX_PAGE_SIZE = 100;

	private ReportValidationSupport() {
	}

	static void validatePagination(int page, int size) {
		if (page < 0) {
			throw new BadRequestException("Page index must be 0 or greater.");
		}
		if (size < 1 || size > MAX_PAGE_SIZE) {
			throw new BadRequestException("Page size must be between 1 and " + MAX_PAGE_SIZE + ".");
		}
	}

	static ReportFilterDTO normalizeAndPopulateBounds(ReportFilterDTO raw, String dateBasis) {
		ReportFilterDTO normalized = new ReportFilterDTO();
		normalized.setDateBasis(dateBasis);
		if (raw == null) {
			return normalized;
		}

		LocalDateTime fromDt = null;
		if (raw.getFrom() != null && !raw.getFrom().isBlank()) {
			String f = raw.getFrom().trim();
			normalized.setFrom(f);
			fromDt = parseFromDateTime(f);
			normalized.setFromBoundary(fromDt);
		}

		LocalDateTime toDt = null;
		boolean exclusiveEnd = false;
		if (raw.getTo() != null && !raw.getTo().isBlank()) {
			String t = raw.getTo().trim();
			normalized.setTo(t);
			ParsedEndBoundary parsedEnd = parseToDateTime(t);
			toDt = parsedEnd.boundary;
			exclusiveEnd = parsedEnd.exclusive;
			normalized.setToBoundaryExclusiveOrInclusive(toDt);
			normalized.setEndBoundaryExclusive(exclusiveEnd);
		}

		if (fromDt != null && toDt != null) {
			boolean invalid = exclusiveEnd ? !fromDt.isBefore(toDt) : fromDt.isAfter(toDt);
			if (invalid) {
				throw new BadRequestException("Invalid date range: 'from' date cannot be after 'to' date.");
			}
		}

		if (raw.getCategory() != null && !raw.getCategory().isBlank()) {
			normalized.setCategory(NeedValidationSupport.validateCategory(raw.getCategory()));
		}
		if (raw.getUnit() != null && !raw.getUnit().isBlank()) {
			normalized.setUnit(NeedValidationSupport.validateUnit(raw.getUnit()).name());
		}
		if (raw.getArea() != null && !raw.getArea().isBlank()) {
			normalized.setArea(raw.getArea().trim());
		}
		if (raw.getUrgency() != null && !raw.getUrgency().isBlank()) {
			normalized.setUrgency(parseEnum(UrgencyLevel.class, raw.getUrgency(), "urgency").name());
		}
		if (raw.getStatus() != null && !raw.getStatus().isBlank()) {
			normalized.setStatus(raw.getStatus().trim().toUpperCase(Locale.ROOT));
		}
		if (raw.getVerificationStatus() != null && !raw.getVerificationStatus().isBlank()) {
			normalized.setVerificationStatus(
				parseEnum(DeliveryVerificationStatus.class, raw.getVerificationStatus(), "verificationStatus").name()
			);
		}
		if (raw.getVerificationMethod() != null && !raw.getVerificationMethod().isBlank()) {
			normalized.setVerificationMethod(
				parseEnum(VerificationMethod.class, raw.getVerificationMethod(), "verificationMethod").name()
			);
		}
		normalized.setPartnerId(raw.getPartnerId());
		normalized.setVolunteerId(raw.getVolunteerId());
		if (raw.getMode() != null && !raw.getMode().isBlank()) {
			normalized.setMode(raw.getMode().trim().toUpperCase(Locale.ROOT));
		}
		return normalized;
	}

	static NeedStatus parseNeedStatus(String raw) {
		return raw == null || raw.isBlank() ? null : parseEnum(NeedStatus.class, raw, "status");
	}

	static OfferStatus parseOfferStatus(String raw) {
		return raw == null || raw.isBlank() ? null : parseEnum(OfferStatus.class, raw, "status");
	}

	static AllocationStatus parseAllocationStatus(String raw) {
		return raw == null || raw.isBlank() ? null : parseEnum(AllocationStatus.class, raw, "status");
	}

	static DispatchStatus parseDispatchStatus(String raw) {
		return raw == null || raw.isBlank() ? null : parseEnum(DispatchStatus.class, raw, "status");
	}

	static VerificationStatus parsePartnerVerificationStatus(String raw) {
		return raw == null || raw.isBlank() ? null : parseEnum(VerificationStatus.class, raw, "status");
	}

	static <E extends Enum<E>> E parseEnum(Class<E> enumType, String raw, String fieldName) {
		try {
			return Enum.valueOf(enumType, raw.trim().toUpperCase(Locale.ROOT));
		} catch (IllegalArgumentException ex) {
			throw new BadRequestException("Invalid " + fieldName + " value: '" + raw + "'.");
		}
	}

	static boolean withinRange(LocalDateTime ts, ReportFilterDTO filter) {
		if (filter == null || (filter.getFromBoundary() == null && filter.getToBoundaryExclusiveOrInclusive() == null)) {
			return true;
		}
		if (ts == null) {
			return false;
		}
		if (filter.getFromBoundary() != null && ts.isBefore(filter.getFromBoundary())) {
			return false;
		}
		if (filter.getToBoundaryExclusiveOrInclusive() != null) {
			if (filter.isEndBoundaryExclusive()) {
				return ts.isBefore(filter.getToBoundaryExclusiveOrInclusive());
			}
			return !ts.isAfter(filter.getToBoundaryExclusiveOrInclusive());
		}
		return true;
	}

	static SortSpec parseSort(String rawSort, String defaultField, Sort.Direction defaultDir, Set<String> allowed) {
		if (rawSort == null || rawSort.isBlank()) {
			return new SortSpec(defaultField, defaultDir);
		}
		String[] parts = rawSort.split(",");
		String field = parts[0].trim();
		if (!allowed.contains(field)) {
			throw new BadRequestException(
				"Invalid sort field '" + field + "'. Allowed fields: " + String.join(", ", allowed) + "."
			);
		}
		Sort.Direction dir = defaultDir;
		if (parts.length > 1 && !parts[1].isBlank()) {
			String rawDir = parts[1].trim().toUpperCase(Locale.ROOT);
			if ("ASC".equals(rawDir)) {
				dir = Sort.Direction.ASC;
			} else if ("DESC".equals(rawDir)) {
				dir = Sort.Direction.DESC;
			} else {
				throw new BadRequestException("Invalid sort direction '" + parts[1] + "'. Allowed: asc, desc.");
			}
		}
		return new SortSpec(field, dir);
	}

	static <T> Comparator<T> maybeReverse(Comparator<T> ascComparator, Sort.Direction direction) {
		return direction == Sort.Direction.DESC ? ascComparator.reversed() : ascComparator;
	}

	private static LocalDateTime parseFromDateTime(String raw) {
		try {
			if (!raw.contains("T")) {
				return LocalDate.parse(raw).atStartOfDay();
			}
			return LocalDateTime.parse(raw);
		} catch (DateTimeParseException ex) {
			throw new BadRequestException("Invalid 'from' date format. Use YYYY-MM-DD or YYYY-MM-DDTHH:mm:ss.");
		}
	}

	private static ParsedEndBoundary parseToDateTime(String raw) {
		try {
			if (!raw.contains("T")) {
				return new ParsedEndBoundary(LocalDate.parse(raw).plusDays(1).atStartOfDay(), true);
			}
			return new ParsedEndBoundary(LocalDateTime.parse(raw), false);
		} catch (DateTimeParseException ex) {
			throw new BadRequestException("Invalid 'to' date format. Use YYYY-MM-DD or YYYY-MM-DDTHH:mm:ss.");
		}
	}

	record SortSpec(String field, Sort.Direction direction) {
	}

	private record ParsedEndBoundary(LocalDateTime boundary, boolean exclusive) {
	}
}
