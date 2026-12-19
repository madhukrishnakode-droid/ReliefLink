package com.relieflink.services;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import com.relieflink.dto.PartnerCertificateResource;
import com.relieflink.dto.PartnerRequest;
import com.relieflink.dto.PartnerResponse;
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

@Service
public class PartnerProfileServiceImpl implements PartnerProfileService {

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

	@Value("${app.certificates.max-file-bytes:5242880}")
	private long maxCertificateBytes;

	@Override
	@Transactional
	public PartnerResponse registerOrganization(String userEmail, PartnerRequest request) {
		return registerOrganizationInternal(userEmail, request, null, false);
	}

	@Override
	@Transactional
	public PartnerResponse registerOrganization(
			String userEmail,
			PartnerRequest request,
			MultipartFile certificateFile) {
		return registerOrganizationInternal(userEmail, request, certificateFile, true);
	}

	private PartnerResponse registerOrganizationInternal(
			String userEmail,
			PartnerRequest request,
			MultipartFile certificateFile,
			boolean requireCertificate) {
		User partnerUser = loadPartnerUser(userEmail);
		PartnerValidationSupport.validateRequestFields(request);

		String certificateNumber = PartnerValidationSupport.normalizeCertificateNumber(
			request.getCertificateNumber(), requireCertificate
		);
		PartnerValidationSupport.StoredCertificate storedCert = null;
		if (requireCertificate || (certificateFile != null && !certificateFile.isEmpty())) {
			storedCert = PartnerValidationSupport.storeCertificateFile(
				certificateFile, certificateStorageDir, maxCertificateBytes
			);
		}

		if (partnerRepo.existsByUserId(partnerUser.getId())) {
			throw new ConflictException("A partner organization is already registered for this account.");
		}

		PartnerOrganization organization = new PartnerOrganization();
		organization.setUser(partnerUser);
		organization.setName(request.getName().trim());
		organization.setType(PartnerValidationSupport.validateAndNormalizeType(request.getType()));
		organization.setContactPerson(request.getContactPerson().trim());
		organization.setContactNumber(
			PartnerValidationSupport.validateAndNormalizeContactNumber(request.getContactNumber())
		);
		organization.setServiceArea(request.getServiceArea().trim());
		organization.setCertificateNumber(certificateNumber);
		if (storedCert != null) {
			organization.setCertificateFileName(storedCert.originalFilename());
			organization.setCertificateContentType(storedCert.contentType());
			organization.setCertificateStoragePath(storedCert.storagePath());
		}
		organization.setVerificationStatus(VerificationStatus.PENDING);

		try {
			PartnerOrganization saved = partnerRepo.saveAndFlush(organization);
			String certDetail = storedCert != null
				? " Certificate '" + storedCert.originalFilename() + "' (#" + certificateNumber + ") submitted."
				: "";
			auditService.recordEvent(
				partnerUser,
				PartnerValidationSupport.ENTITY_TYPE_PARTNER,
				saved.getId(),
				"PARTNER_REGISTERED",
				"Partner organization '" + saved.getName() + "' registered with status PENDING." + certDetail
			);
			notificationService.notifyUsers(
				recipientService.getAllAdmins(),
				NotificationType.PARTNER_REGISTERED,
				NotificationSeverity.INFO,
				"New partner organization registered",
				"Partner organization '" + saved.getName() + "' (" + saved.getServiceArea() + ") is awaiting Admin verification.",
				PartnerValidationSupport.ENTITY_TYPE_PARTNER,
				saved.getId(),
				"PARTNER_REGISTERED:" + saved.getId()
			);
			return PartnerValidationSupport.toPartnerResponse(saved);
		} catch (DataIntegrityViolationException ex) {
			throw new ConflictException("A partner organization is already registered for this account.");
		}
	}

	@Override
	@Transactional(readOnly = true)
	public PartnerResponse getMyOrganization(String userEmail) {
		User partnerUser = loadPartnerUser(userEmail);
		PartnerOrganization organization = partnerRepo.findByUserId(partnerUser.getId())
			.orElseThrow(() -> new ResourceNotFoundException(
				"Partner organization profile has not been registered yet."
			));
		return PartnerValidationSupport.toPartnerResponse(organization);
	}

	@Override
	@Transactional
	public PartnerResponse updateMyOrganization(String userEmail, PartnerRequest request) {
		User partnerUser = loadPartnerUser(userEmail);
		PartnerValidationSupport.validateRequestFields(request);

		PartnerOrganization organization = partnerRepo.findByUserId(partnerUser.getId())
			.orElseThrow(() -> new ResourceNotFoundException(
				"Partner organization profile has not been registered yet."
			));

		String normalizedName = request.getName().trim();
		String normalizedType = PartnerValidationSupport.validateAndNormalizeType(request.getType());
		String normalizedContactPerson = request.getContactPerson().trim();
		String normalizedContactNumber =
			PartnerValidationSupport.validateAndNormalizeContactNumber(request.getContactNumber());
		String normalizedServiceArea = request.getServiceArea().trim();
		String normalizedCertNumber = PartnerValidationSupport.normalizeCertificateNumber(
			request.getCertificateNumber(), false
		);

		if (organization.getVerificationStatus() == VerificationStatus.VERIFIED) {
			boolean certChanged = normalizedCertNumber != null
				&& !normalizedCertNumber.equals(organization.getCertificateNumber());
			boolean identityChanged =
				!organization.getName().equals(normalizedName)
				|| !organization.getType().equals(normalizedType)
				|| !organization.getServiceArea().equals(normalizedServiceArea)
				|| certChanged;

			if (identityChanged) {
				throw new ConflictException(
					"Verified organizations can only update contact person and contact number. "
					+ "Organization name, type, service area, and NGO certificate cannot be modified after verification."
				);
			}

			organization.setContactPerson(normalizedContactPerson);
			organization.setContactNumber(normalizedContactNumber);
		} else {
			organization.setName(normalizedName);
			organization.setType(normalizedType);
			organization.setContactPerson(normalizedContactPerson);
			organization.setContactNumber(normalizedContactNumber);
			organization.setServiceArea(normalizedServiceArea);
			if (normalizedCertNumber != null) {
				organization.setCertificateNumber(normalizedCertNumber);
			}
		}

		PartnerOrganization saved = partnerRepo.saveAndFlush(organization);
		auditService.recordEvent(
			partnerUser,
			PartnerValidationSupport.ENTITY_TYPE_PARTNER,
			saved.getId(),
			"PARTNER_PROFILE_UPDATED",
			"Partner organization profile updated while in status " + saved.getVerificationStatus().name() + "."
		);
		return PartnerValidationSupport.toPartnerResponse(saved);
	}

	@Override
	@Transactional
	public PartnerResponse uploadMyCertificate(
			String userEmail,
			String certificateNumber,
			MultipartFile certificateFile) {
		User partnerUser = loadPartnerUser(userEmail);
		PartnerOrganization organization = partnerRepo.findByUserId(partnerUser.getId())
			.orElseThrow(() -> new ResourceNotFoundException(
				"Partner organization profile has not been registered yet."
			));

		if (organization.getVerificationStatus() == VerificationStatus.VERIFIED) {
			throw new ConflictException(
				"Verified organizations cannot replace their verified NGO certificate."
			);
		}

		String normalizedCertNumber = PartnerValidationSupport.normalizeCertificateNumber(certificateNumber, false);
		if (normalizedCertNumber != null) {
			organization.setCertificateNumber(normalizedCertNumber);
		} else if (organization.getCertificateNumber() == null || organization.getCertificateNumber().isBlank()) {
			throw new BadRequestException("NGO certificate number is required.");
		}

		PartnerValidationSupport.StoredCertificate stored = PartnerValidationSupport.storeCertificateFile(
			certificateFile, certificateStorageDir, maxCertificateBytes
		);
		organization.setCertificateFileName(stored.originalFilename());
		organization.setCertificateContentType(stored.contentType());
		organization.setCertificateStoragePath(stored.storagePath());

		PartnerOrganization saved = partnerRepo.saveAndFlush(organization);
		auditService.recordEvent(
			partnerUser,
			PartnerValidationSupport.ENTITY_TYPE_PARTNER,
			saved.getId(),
			"PARTNER_CERTIFICATE_UPLOADED",
			"Uploaded NGO certificate '" + stored.originalFilename() + "' (#" + saved.getCertificateNumber() + ")."
		);
		return PartnerValidationSupport.toPartnerResponse(saved);
	}

	@Override
	@Transactional(readOnly = true)
	public PartnerCertificateResource getMyCertificate(String userEmail) {
		User partnerUser = loadPartnerUser(userEmail);
		PartnerOrganization organization = partnerRepo.findByUserId(partnerUser.getId())
			.orElseThrow(() -> new ResourceNotFoundException(
				"Partner organization profile has not been registered yet."
			));
		return PartnerValidationSupport.loadCertificateResource(organization, certificateStorageDir);
	}

	@Override
	@Transactional
	public PartnerResponse resubmitOrganization(String userEmail) {
		User partnerUser = loadPartnerUser(userEmail);
		PartnerOrganization organization = partnerRepo.findByUserId(partnerUser.getId())
			.orElseThrow(() -> new ResourceNotFoundException(
				"Partner organization profile has not been registered yet."
			));

		if (organization.getVerificationStatus() != VerificationStatus.REJECTED) {
			throw new ConflictException("Only rejected organizations can be resubmitted for verification.");
		}

		validateExistingDetails(organization);

		organization.setVerificationStatus(VerificationStatus.PENDING);
		organization.setVerificationRemarks(null);
		organization.setVerifiedBy(null);
		organization.setVerifiedAt(null);

		PartnerOrganization saved = partnerRepo.saveAndFlush(organization);
		auditService.recordEvent(
			partnerUser,
			PartnerValidationSupport.ENTITY_TYPE_PARTNER,
			saved.getId(),
			"PARTNER_RESUBMITTED",
			"Rejected partner organization '" + saved.getName() + "' resubmitted for verification."
		);
		notificationService.notifyUsers(
			recipientService.getAllAdmins(),
			NotificationType.PARTNER_RESUBMITTED,
			NotificationSeverity.INFO,
			"Partner organization resubmitted",
			"Partner organization '" + saved.getName() + "' updated and resubmitted its application for Admin verification.",
			PartnerValidationSupport.ENTITY_TYPE_PARTNER,
			saved.getId(),
			"PARTNER_RESUBMITTED:" + saved.getId() + ":" + System.nanoTime()
		);
		return PartnerValidationSupport.toPartnerResponse(saved);
	}

	private User loadPartnerUser(String userEmail) {
		String normalizedEmail = PartnerValidationSupport.normalizeEmail(userEmail);
		User user = userRepo.findByEmail(normalizedEmail)
			.orElseThrow(() -> new ResourceNotFoundException("Authenticated partner user not found."));
		if (user.getRole() != Role.PARTNER) {
			throw new AccessDeniedException("Only users with the PARTNER role can manage a partner organization.");
		}
		return user;
	}

	private void validateExistingDetails(PartnerOrganization org) {
		if (org.getName() == null || org.getName().isBlank()
				|| org.getContactPerson() == null || org.getContactPerson().isBlank()
				|| org.getServiceArea() == null || org.getServiceArea().isBlank()) {
			throw new BadRequestException("Complete organization details are required before resubmission.");
		}
		PartnerValidationSupport.validateAndNormalizeType(org.getType());
		PartnerValidationSupport.validateAndNormalizeContactNumber(org.getContactNumber());
	}
}
