package com.relieflink.services;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.web.multipart.MultipartFile;

import com.relieflink.dto.AuditEventDTO;
import com.relieflink.dto.PartnerCertificateResource;
import com.relieflink.dto.PartnerDetailsDTO;
import com.relieflink.dto.PartnerRequest;
import com.relieflink.dto.PartnerResponse;
import com.relieflink.exceptions.BadRequestException;
import com.relieflink.exceptions.PayloadTooLargeException;
import com.relieflink.exceptions.ResourceNotFoundException;
import com.relieflink.exceptions.UnsupportedMediaTypeException;
import com.relieflink.models.PartnerOrganization;
import com.relieflink.models.User;

final class PartnerValidationSupport {

	static final String ENTITY_TYPE_PARTNER = "PartnerOrganization";
	private static final Set<String> ALLOWED_CERT_TYPES = Set.of(
		"application/pdf",
		"image/png",
		"image/jpeg",
		"image/jpg"
	);
	private static final Set<String> ALLOWED_CERT_EXTENSIONS = Set.of(".pdf", ".png", ".jpg", ".jpeg");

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

	static String normalizeCertificateNumber(String rawCertificateNumber, boolean required) {
		if (rawCertificateNumber == null || rawCertificateNumber.isBlank()) {
			if (required) {
				throw new BadRequestException("NGO certificate number is required.");
			}
			return null;
		}
		String trimmed = rawCertificateNumber.trim();
		if (trimmed.length() > 120) {
			throw new BadRequestException("NGO certificate number must not exceed 120 characters.");
		}
		return trimmed;
	}

	static StoredCertificate storeCertificateFile(MultipartFile file, String storageDir, long maxFileBytes) {
		if (file == null || file.isEmpty()) {
			throw new BadRequestException("NGO certificate file is required.");
		}
		if (file.getSize() > maxFileBytes) {
			throw new PayloadTooLargeException(
				"Certificate file exceeds maximum permitted size of " + maxFileBytes + " bytes."
			);
		}
		String contentType = file.getContentType() != null
			? file.getContentType().trim().toLowerCase(Locale.ROOT)
			: "";
		String originalName = file.getOriginalFilename() != null ? file.getOriginalFilename() : "";
		String cleanOriginal = Paths.get(originalName).getFileName().toString()
			.replaceAll("[^a-zA-Z0-9._-]", "_");
		if (cleanOriginal.isBlank()) {
			cleanOriginal = "ngo-certificate";
		}
		if (cleanOriginal.length() > 180) {
			cleanOriginal = cleanOriginal.substring(cleanOriginal.length() - 180);
		}

		String extension = "";
		int dotIdx = cleanOriginal.lastIndexOf('.');
		if (dotIdx >= 0) {
			extension = cleanOriginal.substring(dotIdx).toLowerCase(Locale.ROOT);
		}
		if (!ALLOWED_CERT_TYPES.contains(contentType) || !ALLOWED_CERT_EXTENSIONS.contains(extension)) {
			throw new UnsupportedMediaTypeException(
				"Unsupported NGO certificate format. Allowed formats: PDF, PNG, JPEG."
			);
		}

		try (InputStream is = file.getInputStream()) {
			byte[] header = new byte[8];
			int read = is.read(header);
			if (!matchesCertificateMagicBytes(header, read, extension)) {
				throw new UnsupportedMediaTypeException(
					"Certificate file content does not match permitted PDF, PNG, or JPEG formats."
				);
			}
		} catch (IOException ex) {
			throw new BadRequestException("Unable to read uploaded certificate file.");
		}

		String safeExt = ".jpeg".equals(extension) ? ".jpg" : extension;
		String storedName = "cert-" + UUID.randomUUID() + safeExt;
		String normalizedType = "image/jpg".equals(contentType) ? "image/jpeg" : contentType;
		try {
			Path root = Paths.get(storageDir).toAbsolutePath().normalize();
			Files.createDirectories(root);
			Path destination = root.resolve(storedName).normalize();
			if (!destination.startsWith(root)) {
				throw new BadRequestException("Invalid certificate storage path.");
			}
			try (InputStream in = file.getInputStream()) {
				Files.copy(in, destination, StandardCopyOption.REPLACE_EXISTING);
			}
			return new StoredCertificate(cleanOriginal, normalizedType, storedName);
		} catch (IOException ex) {
			throw new IllegalStateException("Failed to store NGO certificate safely.", ex);
		}
	}

	static PartnerCertificateResource loadCertificateResource(PartnerOrganization org, String storageDir) {
		if (org == null || org.getCertificateStoragePath() == null || org.getCertificateStoragePath().isBlank()) {
			throw new ResourceNotFoundException("No NGO certificate file has been uploaded for this organization.");
		}
		try {
			Path root = Paths.get(storageDir).toAbsolutePath().normalize();
			Path filePath = root.resolve(org.getCertificateStoragePath()).normalize();
			if (!filePath.startsWith(root) || !Files.exists(filePath)) {
				throw new ResourceNotFoundException("Uploaded NGO certificate file could not be found.");
			}
			byte[] bytes = Files.readAllBytes(filePath);
			String contentType = org.getCertificateContentType() != null
				? org.getCertificateContentType()
				: "application/octet-stream";
			String fileName = org.getCertificateFileName() != null
				? org.getCertificateFileName()
				: "ngo-certificate";
			return new PartnerCertificateResource(bytes, contentType, fileName);
		} catch (IOException ex) {
			throw new ResourceNotFoundException("Unable to read uploaded NGO certificate file.");
		}
	}

	private static boolean matchesCertificateMagicBytes(byte[] header, int len, String extension) {
		if (len < 4) {
			return false;
		}
		boolean isJpeg = (header[0] & 0xFF) == 0xFF && (header[1] & 0xFF) == 0xD8 && (header[2] & 0xFF) == 0xFF;
		boolean isPng = (header[0] & 0xFF) == 0x89 && header[1] == 'P' && header[2] == 'N' && header[3] == 'G';
		boolean isPdf = header[0] == '%' && header[1] == 'P' && header[2] == 'D' && header[3] == 'F';
		if (".jpg".equals(extension) || ".jpeg".equals(extension)) {
			return isJpeg;
		}
		if (".png".equals(extension)) {
			return isPng;
		}
		if (".pdf".equals(extension)) {
			return isPdf;
		}
		return false;
	}

	record StoredCertificate(String originalFilename, String contentType, String storagePath) {
	}

	static PartnerResponse toPartnerResponse(PartnerOrganization org) {
		boolean hasCertificate = org.getCertificateStoragePath() != null
			&& !org.getCertificateStoragePath().isBlank();
		return new PartnerResponse(
			org.getId(),
			org.getName(),
			org.getType(),
			org.getContactPerson(),
			org.getContactNumber(),
			org.getServiceArea(),
			org.getCertificateNumber(),
			org.getCertificateFileName(),
			org.getCertificateContentType(),
			hasCertificate,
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
		boolean hasCertificate = org.getCertificateStoragePath() != null
			&& !org.getCertificateStoragePath().isBlank();
		return new PartnerDetailsDTO(
			org.getId(),
			org.getName(),
			org.getType(),
			org.getContactPerson(),
			org.getContactNumber(),
			org.getServiceArea(),
			org.getCertificateNumber(),
			org.getCertificateFileName(),
			org.getCertificateContentType(),
			hasCertificate,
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
