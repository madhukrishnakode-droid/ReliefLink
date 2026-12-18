package com.relieflink.models;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class CoordinatorAreaSupport {

	private CoordinatorAreaSupport() {
	}

	public static List<String> parseStoredAreas(String raw) {
		if (raw == null || raw.isBlank()) {
			return List.of();
		}
		String[] lines = raw.split("\\r?\\n");
		Map<String, String> unique = new LinkedHashMap<>();
		for (String line : lines) {
			String cleaned = cleanArea(line);
			if (cleaned != null) {
				unique.putIfAbsent(normalizeKey(cleaned), cleaned);
			}
		}
		return List.copyOf(unique.values());
	}

	public static List<String> normalizeAreaList(List<String> rawAreas) {
		if (rawAreas == null || rawAreas.isEmpty()) {
			return List.of();
		}
		Map<String, String> unique = new LinkedHashMap<>();
		for (String item : rawAreas) {
			String cleaned = cleanArea(item);
			if (cleaned != null) {
				unique.putIfAbsent(normalizeKey(cleaned), cleaned);
			}
		}
		return new ArrayList<>(unique.values());
	}

	public static String serializeAreas(List<String> areas) {
		List<String> normalized = normalizeAreaList(areas);
		if (normalized.isEmpty()) {
			return null;
		}
		return String.join("\n", normalized);
	}

	public static String normalizeKey(String area) {
		return area == null ? "" : area.trim().toLowerCase(Locale.ROOT);
	}

	public static boolean hasAreaAccess(User coordinator, String targetArea) {
		if (coordinator == null || coordinator.getRole() != Role.COORDINATOR || targetArea == null) {
			return false;
		}
		String targetKey = normalizeKey(targetArea);
		if (targetKey.isEmpty()) {
			return false;
		}
		for (String assigned : coordinator.getAssignedAreaList()) {
			if (normalizeKey(assigned).equals(targetKey)) {
				return true;
			}
		}
		return false;
	}

	public static List<String> normalizedAreaKeys(User coordinator) {
		if (coordinator == null || coordinator.getRole() != Role.COORDINATOR) {
			return List.of();
		}
		List<String> keys = new ArrayList<>();
		for (String assigned : coordinator.getAssignedAreaList()) {
			String key = normalizeKey(assigned);
			if (!key.isEmpty() && !keys.contains(key)) {
				keys.add(key);
			}
		}
		return List.copyOf(keys);
	}

	public static void requireApprovedCoordinator(User coordinator, String actionDescription) {
		if (coordinator == null || coordinator.getRole() != Role.COORDINATOR) {
			throw new org.springframework.security.access.AccessDeniedException(
				"Only field coordinators can " + actionDescription + "."
			);
		}
		CoordinatorApprovalStatus approvalStatus = coordinator.resolveCoordinatorApprovalStatus();
		if (approvalStatus == CoordinatorApprovalStatus.PENDING) {
			throw new org.springframework.security.access.AccessDeniedException(
				"Your Field Coordinator registration is pending administrator approval before you can "
				+ actionDescription + "."
			);
		}
		if (approvalStatus == CoordinatorApprovalStatus.REJECTED) {
			throw new org.springframework.security.access.AccessDeniedException(
				"Your Field Coordinator registration was rejected. Review feedback and resubmit before you can "
				+ actionDescription + "."
			);
		}
	}

	public static void requireAreaAccess(User coordinator, String targetArea, String actionDescription) {
		requireApprovedCoordinator(coordinator, actionDescription);
		List<String> assigned = coordinator.getAssignedAreaList();
		if (assigned.isEmpty()) {
			throw new org.springframework.security.access.AccessDeniedException(
				"No service areas are assigned to your Field Coordinator account yet. "
				+ "Contact an Administrator before you can " + actionDescription + "."
			);
		}
		if (!hasAreaAccess(coordinator, targetArea)) {
			throw new org.springframework.security.access.AccessDeniedException(
				"Area '" + targetArea + "' is outside your assigned service areas (" + String.join(", ", assigned) + ")."
			);
		}
	}

	private static String cleanArea(String value) {
		if (value == null) {
			return null;
		}
		String cleaned = value.replace('\r', ' ').replace('\n', ' ').trim();
		return cleaned.isEmpty() ? null : cleaned;
	}
}
