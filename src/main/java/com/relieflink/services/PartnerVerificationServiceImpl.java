package com.relieflink.services;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.relieflink.dto.AuditEventDTO;
import com.relieflink.dto.PagedResponse;
import com.relieflink.dto.PartnerCertificateResource;
import com.relieflink.dto.PartnerDetailsDTO;
import com.relieflink.dto.PartnerRejectionRequest;
import com.relieflink.dto.PartnerVerificationRequest;
import com.relieflink.exceptions.BadRequestException;
import com.relieflink.exceptions.ConflictException;
import com.relieflink.exceptions.ResourceNotFoundException;
import com.relieflink.models.NotificationSeverity;
import com.relieflink.models.NotificationType;
import com.relieflink.models.PartnerOrganization;
import com.relieflink.models.Role;
import com.relieflink.models.User;
import com.relieflink.models.VerificationStatus;
import com.relieflink.repos.PartnerRepo;
import com.relieflink.repos.UserRepo;

import jakarta.persistence.criteria.Predicate;

@Service
public class PartnerVerificationServiceImpl implements PartnerVerificationService {

	private static final int MAX_PAGE_SIZE = 50;
	private static final Set<String> ALLOWED_SORT_FIELDS = Set.of("createdAt", "name", "verifiedAt");

	@Autowired
	private PartnerRepo partnerRepo;

	@Autowired
	private UserRepo userRepo;

	@Autowired
	private AuditService auditService;

	@Autowired
	private NotificationService notificationService;

	@Autowired
	private NotificationRecipientService recipientService;

	@Value("${app.certificates.storage-dir:./uploads/partner-certificates}")
	private String certificateStorageDir;

	@Override
	@Transactional(readOnly = true)
	public PagedResponse<PartnerDetailsDTO> getOrganizations(
			String search,
			String type,
			String area,
			VerificationStatus status,
			int page,
			int size,
			String sort) {
		if (page < 0) {
			throw new BadRequestException("Page index must be 0 or greater.");
		}
		if (size < 1 || size > MAX_PAGE_SIZE) {
			throw new BadRequestException("Page size must be between 1 and " + MAX_PAGE_SIZE + ".");
		}

		Sort sortOrder = parseSort(sort);
		Pageable pageable = PageRequest.of(page, size, sortOrder);
		Specification<PartnerOrganization> spec = buildFilterSpecification(search, type, area, status);

		Page<PartnerOrganization> resultPage = partnerRepo.findAll(spec, pageable);
		List<PartnerDetailsDTO> content = resultPage.getContent().stream()
			.map(org -> PartnerValidationSupport.toPartnerDetailsDTO(org, null))
			.toList();

		return new PagedResponse<>(
			content,
			resultPage.getNumber(),
			resultPage.getSize(),
			resultPage.getTotalElements(),
			resultPage.getTotalPages(),
			resultPage.isFirst(),
			resultPage.isLast()
		);
	}

	@Override
	@Transactional(readOnly = true)
	public PartnerDetailsDTO getOrganizationById(Long id) {
		PartnerOrganization organization = partnerRepo.findDetailsById(id)
			.orElseThrow(() -> new ResourceNotFoundException("Partner organization not found with id: " + id));
		List<AuditEventDTO> history = auditService.getEntityHistory(
			PartnerValidationSupport.ENTITY_TYPE_PARTNER,
			organization.getId()
		);
		return PartnerValidationSupport.toPartnerDetailsDTO(organization, history);
	}

	@Override
	@Transactional(readOnly = true)
	public PagedResponse<PartnerDetailsDTO> getVerifiedOrganizations(
			String search,
			String type,
			String area,
			int page,
			int size,
			String sort) {
		return getOrganizations(search, type, area, VerificationStatus.VERIFIED, page, size, sort);
	}

	@Override
	@Transactional(readOnly = true)
	public PartnerDetailsDTO getVerifiedOrganizationById(Long id) {
		PartnerOrganization organization = partnerRepo.findDetailsById(id)
			.orElseThrow(() -> new ResourceNotFoundException("Partner organization not found with id: " + id));
		if (organization.getVerificationStatus() != VerificationStatus.VERIFIED) {
			throw new AccessDeniedException(
				"Field Coordinators can only inspect VERIFIED partner organizations."
			);
		}
		return PartnerValidationSupport.toPartnerDetailsDTO(organization, null);
	}

	@Override
	@Transactional(readOnly = true)
	public PartnerCertificateResource getOrganizationCertificate(Long id) {
		PartnerOrganization organization = partnerRepo.findById(id)
			.orElseThrow(() -> new ResourceNotFoundException("Partner organization not found with id: " + id));
		return PartnerValidationSupport.loadCertificateResource(organization, certificateStorageDir);
	}

	@Override
	@Transactional
	public PartnerDetailsDTO approveOrganization(
			Long id,
			String adminEmail,
			PartnerVerificationRequest request) {
		User admin = loadAdminUser(adminEmail);
		PartnerOrganization organization = partnerRepo.findDetailsById(id)
			.orElseThrow(() -> new ResourceNotFoundException("Partner organization not found with id: " + id));

		if (organization.getVerificationStatus() != VerificationStatus.PENDING) {
			throw new ConflictException(
				"Only PENDING organizations can be approved. Current status: "
				+ organization.getVerificationStatus().name() + "."
			);
		}

		validateOrganizationReadyForVerification(organization);

		String remarks = (request != null && request.getRemarks() != null && !request.getRemarks().isBlank())
			? request.getRemarks().trim()
			: null;

		organization.setVerificationStatus(VerificationStatus.VERIFIED);
		organization.setVerificationRemarks(remarks);
		organization.setVerifiedBy(admin);
		organization.setVerifiedAt(LocalDateTime.now());

		PartnerOrganization saved = partnerRepo.saveAndFlush(organization);
		String auditDesc = remarks != null
			? "Organization '" + saved.getName() + "' approved (VERIFIED) by Admin. Remarks: " + remarks
			: "Organization '" + saved.getName() + "' approved (VERIFIED) by Admin.";

		auditService.recordEvent(
			admin,
			PartnerValidationSupport.ENTITY_TYPE_PARTNER,
			saved.getId(),
			"PARTNER_VERIFIED",
			auditDesc
		);
		recipientService.resolvePartnerOwner(saved).ifPresent(owner ->
			notificationService.notifyUser(
				owner,
				NotificationType.PARTNER_VERIFIED,
				NotificationSeverity.SUCCESS,
				"Partner organization verified",
				"Your organization '" + saved.getName() + "' has been verified by an Admin and can now publish resource offers.",
				PartnerValidationSupport.ENTITY_TYPE_PARTNER,
				saved.getId(),
				"PARTNER_VERIFIED:" + saved.getId() + ":" + saved.getVerifiedAt()
			)
		);

		List<AuditEventDTO> history = auditService.getEntityHistory(
			PartnerValidationSupport.ENTITY_TYPE_PARTNER,
			saved.getId()
		);
		return PartnerValidationSupport.toPartnerDetailsDTO(saved, history);
	}

	@Override
	@Transactional
	public PartnerDetailsDTO rejectOrganization(
			Long id,
			String adminEmail,
			PartnerRejectionRequest request) {
		User admin = loadAdminUser(adminEmail);
		PartnerOrganization organization = partnerRepo.findDetailsById(id)
			.orElseThrow(() -> new ResourceNotFoundException("Partner organization not found with id: " + id));

		if (organization.getVerificationStatus() != VerificationStatus.PENDING) {
			throw new ConflictException(
				"Only PENDING organizations can be rejected. Current status: "
				+ organization.getVerificationStatus().name() + "."
			);
		}

		if (request == null || request.getReason() == null || request.getReason().isBlank()) {
			throw new BadRequestException("Rejection reason is required.");
		}
		String reason = request.getReason().trim();

		organization.setVerificationStatus(VerificationStatus.REJECTED);
		organization.setVerificationRemarks(reason);
		organization.setVerifiedBy(admin);
		organization.setVerifiedAt(LocalDateTime.now());

		PartnerOrganization saved = partnerRepo.saveAndFlush(organization);
		auditService.recordEvent(
			admin,
			PartnerValidationSupport.ENTITY_TYPE_PARTNER,
			saved.getId(),
			"PARTNER_REJECTED",
			"Organization '" + saved.getName() + "' rejected (REJECTED) by Admin. Reason: " + reason
		);
		recipientService.resolvePartnerOwner(saved).ifPresent(owner ->
			notificationService.notifyUser(
				owner,
				NotificationType.PARTNER_REJECTED,
				NotificationSeverity.WARNING,
				"Partner organization application rejected",
				"Your organization '" + saved.getName() + "' was rejected during Admin review. Reason: " + reason,
				PartnerValidationSupport.ENTITY_TYPE_PARTNER,
				saved.getId(),
				"PARTNER_REJECTED:" + saved.getId() + ":" + saved.getVerifiedAt()
			)
		);

		List<AuditEventDTO> history = auditService.getEntityHistory(
			PartnerValidationSupport.ENTITY_TYPE_PARTNER,
			saved.getId()
		);
		return PartnerValidationSupport.toPartnerDetailsDTO(saved, history);
	}

	@Override
	@Transactional(readOnly = true)
	public PartnerOrganization requireVerifiedPartner(String partnerEmail) {
		String normalizedEmail = PartnerValidationSupport.normalizeEmail(partnerEmail);
		User user = userRepo.findByEmail(normalizedEmail)
			.orElseThrow(() -> new AccessDeniedException("Authenticated partner user not found."));
		if (user.getRole() != Role.PARTNER) {
			throw new AccessDeniedException("Only users with the PARTNER role are permitted.");
		}

		PartnerOrganization organization = partnerRepo.findByUserId(user.getId())
			.orElseThrow(() -> new AccessDeniedException(
				"Partner organization registration is required before performing this operation."
			));

		if (organization.getVerificationStatus() != VerificationStatus.VERIFIED) {
			throw new AccessDeniedException(
				"Partner organization must be VERIFIED before publishing resource offers. Current status: "
				+ organization.getVerificationStatus().name() + "."
			);
		}
		return organization;
	}

	private User loadAdminUser(String adminEmail) {
		String normalizedEmail = PartnerValidationSupport.normalizeEmail(adminEmail);
		User user = userRepo.findByEmail(normalizedEmail)
			.orElseThrow(() -> new ResourceNotFoundException("Authenticated administrator user not found."));
		if (user.getRole() != Role.ADMIN) {
			throw new AccessDeniedException("Only administrators can perform organization verification decisions.");
		}
		return user;
	}

	private void validateOrganizationReadyForVerification(PartnerOrganization org) {
		if (org.getName() == null || org.getName().isBlank()
				|| org.getType() == null || org.getType().isBlank()
				|| org.getContactPerson() == null || org.getContactPerson().isBlank()
				|| org.getContactNumber() == null || org.getContactNumber().isBlank()
				|| org.getServiceArea() == null || org.getServiceArea().isBlank()) {
			throw new BadRequestException("Organization is missing required profile information.");
		}
	}

	private Sort parseSort(String rawSort) {
		if (rawSort == null || rawSort.isBlank()) {
			return Sort.by(Sort.Direction.DESC, "createdAt");
		}
		String[] parts = rawSort.split(",");
		String field = parts[0].trim();
		if (!ALLOWED_SORT_FIELDS.contains(field)) {
			throw new BadRequestException(
				"Invalid sort field '" + field + "'. Allowed values: createdAt, name, verifiedAt."
			);
		}
		Sort.Direction direction = Sort.Direction.DESC;
		if (parts.length > 1) {
			String dirStr = parts[1].trim().toUpperCase(Locale.ROOT);
			if ("ASC".equals(dirStr)) {
				direction = Sort.Direction.ASC;
			} else if ("DESC".equals(dirStr)) {
				direction = Sort.Direction.DESC;
			} else {
				throw new BadRequestException("Invalid sort direction. Use 'asc' or 'desc'.");
			}
		}
		return Sort.by(direction, field);
	}

	private Specification<PartnerOrganization> buildFilterSpecification(
			String search,
			String type,
			String area,
			VerificationStatus status) {
		return (root, query, cb) -> {
			List<Predicate> predicates = new ArrayList<>();

			if (search != null && !search.isBlank()) {
				String pattern = "%" + search.trim().toLowerCase(Locale.ROOT) + "%";
				predicates.add(cb.or(
					cb.like(cb.lower(root.get("name")), pattern),
					cb.like(cb.lower(root.get("contactPerson")), pattern)
				));
			}

			if (type != null && !type.isBlank()) {
				predicates.add(cb.equal(cb.lower(root.get("type")), type.trim().toLowerCase(Locale.ROOT)));
			}

			if (area != null && !area.isBlank()) {
				String areaPattern = "%" + area.trim().toLowerCase(Locale.ROOT) + "%";
				predicates.add(cb.like(cb.lower(root.get("serviceArea")), areaPattern));
			}

			if (status != null) {
				predicates.add(cb.equal(root.get("verificationStatus"), status));
			}

			return cb.and(predicates.toArray(new Predicate[0]));
		};
	}
}
