package com.sample.reliefLink.partner.service;

import com.sample.reliefLink.audit.service.AuditService;
import com.sample.reliefLink.auth.AppUser;
import com.sample.reliefLink.auth.AppUserRepository;
import com.sample.reliefLink.auth.Role;
import com.sample.reliefLink.exception.BadRequestException;
import com.sample.reliefLink.exception.DuplicateResourceException;
import com.sample.reliefLink.exception.ForbiddenOperationException;
import com.sample.reliefLink.exception.InvalidStateTransitionException;
import com.sample.reliefLink.exception.ResourceNotFoundException;
import com.sample.reliefLink.partner.dto.PartnerRequestDTO;
import com.sample.reliefLink.partner.dto.PartnerResponseDTO;
import com.sample.reliefLink.partner.dto.PartnerUpdateDTO;
import com.sample.reliefLink.partner.dto.PartnerVerificationDTO;
import com.sample.reliefLink.partner.dto.PartnerVerificationHistoryDTO;
import com.sample.reliefLink.partner.entity.PartnerOrganization;
import com.sample.reliefLink.partner.entity.PartnerVerificationHistory;
import com.sample.reliefLink.partner.enums.VerificationStatus;
import com.sample.reliefLink.partner.repository.PartnerRepository;
import com.sample.reliefLink.partner.repository.PartnerVerificationHistoryRepository;
import com.sample.reliefLink.storage.FileStorageService;
import org.springframework.core.io.Resource;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

@Service
public class PartnerService {

    private static final String ENTITY_PARTNER = "PARTNER_ORGANIZATION";

    private final PartnerRepository partnerRepository;
    private final AppUserRepository appUserRepository;
    private final PartnerVerificationHistoryRepository verificationHistoryRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuditService auditService;
    private final FileStorageService fileStorageService;

    public PartnerService(
            PartnerRepository partnerRepository,
            AppUserRepository appUserRepository,
            PartnerVerificationHistoryRepository verificationHistoryRepository,
            PasswordEncoder passwordEncoder,
            AuditService auditService,
            FileStorageService fileStorageService) {
        this.partnerRepository = partnerRepository;
        this.appUserRepository = appUserRepository;
        this.verificationHistoryRepository = verificationHistoryRepository;
        this.passwordEncoder = passwordEncoder;
        this.auditService = auditService;
        this.fileStorageService = fileStorageService;
    }

    @Transactional
    public PartnerResponseDTO registerPartner(PartnerRequestDTO request) {
        return registerPartner(request, null);
    }

    @Transactional
    public PartnerResponseDTO registerPartner(
            PartnerRequestDTO request,
            MultipartFile certificateFile) {
        String email = request.getEmail().trim().toLowerCase();
        if (partnerRepository.existsByEmailIgnoreCase(email)
                || appUserRepository.existsByEmailIgnoreCase(email)) {
            throw new DuplicateResourceException("An account already exists for this email");
        }

        PartnerOrganization partner = new PartnerOrganization();
        partner.setName(request.getName().trim());
        partner.setType(request.getType().trim().toUpperCase());
        partner.setContactPerson(request.getContactPerson().trim());
        partner.setPhone(request.getPhone().trim());
        partner.setServiceArea(request.getServiceArea().trim());
        partner.setEmail(email);
        partner.setRegistrationNumber(trimToNull(request.getRegistrationNumber()));
        partner.setDescription(trimToNull(request.getDescription()));
        partner.setWebsite(trimToNull(request.getWebsite()));
        partner.setVerificationDocumentRef(trimToNull(request.getVerificationDocumentRef()));
        partner.setCertificateNumber(trimToNull(request.getCertificateNumber()));
        if (certificateFile != null && !certificateFile.isEmpty()) {
            FileStorageService.StoredFile stored = fileStorageService.storeCertificate(certificateFile);
            partner.setCertificateFileName(stored.originalFilename());
            partner.setCertificateContentType(stored.contentType());
            partner.setCertificateStoragePath(stored.relativePath());
        }
        partner.setVerificationStatus(VerificationStatus.PENDING);

        PartnerOrganization savedPartner = partnerRepository.save(partner);

        AppUser user = new AppUser();
        user.setName(savedPartner.getContactPerson());
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode(request.getPassword()));
        user.setRole(Role.PARTNER);
        user.setEnabled(true);
        user.setPartnerId(savedPartner.getId());
        AppUser savedUser = appUserRepository.save(user);

        auditService.recordUserAction(
                savedUser.getId(),
                email,
                ENTITY_PARTNER,
                savedPartner.getId(),
                "PARTNER_REGISTERED",
                "Registered partner organization '" + savedPartner.getName() + "' with status PENDING");

        return mapToResponse(savedPartner, List.of());
    }

    @Transactional
    public PartnerResponseDTO verifyPartner(
            Long id, PartnerVerificationDTO request, String reviewerEmail) {
        PartnerOrganization partner = findPartnerOrThrow(id);

        if (request.getVerificationStatus() == null
                || request.getVerificationStatus() == VerificationStatus.PENDING) {
            throw new BadRequestException("Select VERIFIED or REJECTED");
        }

        if (reviewerEmail != null && partner.getEmail().equalsIgnoreCase(reviewerEmail.trim())) {
            throw new ForbiddenOperationException("Partners cannot verify their own organization");
        }

        VerificationStatus previousStatus = partner.getVerificationStatus();
        if (previousStatus != VerificationStatus.PENDING) {
            throw new InvalidStateTransitionException(
                    "Organization has already been reviewed (current status: " + previousStatus + ")");
        }

        if (request.getVerificationStatus() == VerificationStatus.REJECTED
                && (request.getReason() == null || request.getReason().isBlank())) {
            throw new BadRequestException("A rejection reason is required");
        }

        LocalDateTime reviewedAt = LocalDateTime.now();
        String trimmedReason = request.getVerificationStatus() == VerificationStatus.REJECTED
                ? request.getReason().trim()
                : trimToNull(request.getReason());

        partner.setVerificationStatus(request.getVerificationStatus());
        partner.setReviewedBy(reviewerEmail);
        partner.setReviewedAt(reviewedAt);
        partner.setRejectionReason(
                request.getVerificationStatus() == VerificationStatus.REJECTED ? trimmedReason : null);

        PartnerOrganization saved = partnerRepository.save(partner);

        PartnerVerificationHistory history = new PartnerVerificationHistory();
        history.setPartner(saved);
        history.setPreviousStatus(previousStatus);
        history.setNewStatus(saved.getVerificationStatus());
        history.setReason(trimmedReason);
        history.setReviewedBy(reviewerEmail);
        history.setReviewedAt(reviewedAt);
        verificationHistoryRepository.save(history);

        String action = saved.getVerificationStatus() == VerificationStatus.VERIFIED
                ? "PARTNER_VERIFIED"
                : "PARTNER_REJECTED";
        String desc = saved.getVerificationStatus() == VerificationStatus.VERIFIED
                ? "Verified partner organization '" + saved.getName() + "'"
                : "Rejected partner organization '" + saved.getName() + "' with reason: " + trimmedReason;
        auditService.recordUserAction(null, reviewerEmail, ENTITY_PARTNER, saved.getId(), action, desc);

        return mapToResponse(saved, getHistoryForPartner(saved.getId()));
    }

    @Transactional(readOnly = true)
    public PartnerResponseDTO getMyProfile(Long partnerId) {
        PartnerOrganization partner = findPartnerOrThrow(partnerId);
        return mapToResponse(partner, getHistoryForPartner(partnerId));
    }

    @Transactional
    public PartnerResponseDTO updateMyProfile(
            Long partnerId, PartnerUpdateDTO request, String actorEmail) {
        PartnerOrganization partner = findPartnerOrThrow(partnerId);

        boolean legalIdentityChanged = false;

        if (request.getName() != null) {
            String newName = request.getName().trim();
            if (!Objects.equals(partner.getName(), newName)) {
                legalIdentityChanged = true;
                partner.setName(newName);
            }
        }
        if (request.getContactPerson() != null) {
            String newContact = request.getContactPerson().trim();
            partner.setContactPerson(newContact);
            appUserRepository.findByEmailIgnoreCase(partner.getEmail()).ifPresent(user -> {
                user.setName(newContact);
                appUserRepository.save(user);
            });
        }
        if (request.getPhone() != null) {
            partner.setPhone(request.getPhone().trim());
        }
        if (request.getServiceArea() != null) {
            partner.setServiceArea(request.getServiceArea().trim());
        }
        if (request.getRegistrationNumber() != null) {
            String newReg = trimToNull(request.getRegistrationNumber());
            if (!Objects.equals(partner.getRegistrationNumber(), newReg)) {
                legalIdentityChanged = true;
                partner.setRegistrationNumber(newReg);
            }
        }
        if (request.getDescription() != null) {
            partner.setDescription(trimToNull(request.getDescription()));
        }
        if (request.getWebsite() != null) {
            partner.setWebsite(trimToNull(request.getWebsite()));
        }
        if (request.getVerificationDocumentRef() != null) {
            partner.setVerificationDocumentRef(trimToNull(request.getVerificationDocumentRef()));
        }
        if (request.getCertificateNumber() != null) {
            String newCertNum = trimToNull(request.getCertificateNumber());
            if (!Objects.equals(partner.getCertificateNumber(), newCertNum)) {
                legalIdentityChanged = true;
                partner.setCertificateNumber(newCertNum);
            }
        }

        if (legalIdentityChanged && partner.getVerificationStatus() == VerificationStatus.VERIFIED) {
            partner.setVerificationStatus(VerificationStatus.PENDING);
            partner.setRejectionReason(null);

            PartnerVerificationHistory history = new PartnerVerificationHistory();
            history.setPartner(partner);
            history.setPreviousStatus(VerificationStatus.VERIFIED);
            history.setNewStatus(VerificationStatus.PENDING);
            history.setReason("Organization legal identity fields updated; re-verification required");
            history.setReviewedBy(actorEmail);
            history.setReviewedAt(LocalDateTime.now());
            verificationHistoryRepository.save(history);
        }

        PartnerOrganization saved = partnerRepository.save(partner);
        auditService.recordUserAction(
                null,
                actorEmail,
                ENTITY_PARTNER,
                saved.getId(),
                "PARTNER_PROFILE_UPDATED",
                "Updated profile for partner '" + saved.getName() + "'"
                        + (legalIdentityChanged ? " (re-verification triggered)" : ""));

        return mapToResponse(saved, getHistoryForPartner(saved.getId()));
    }

    @Transactional
    public PartnerResponseDTO resubmitForVerification(Long partnerId, String actorEmail) {
        PartnerOrganization partner = findPartnerOrThrow(partnerId);
        if (partner.getVerificationStatus() != VerificationStatus.REJECTED) {
            throw new InvalidStateTransitionException(
                    "Only rejected organizations can resubmit for verification");
        }

        partner.setVerificationStatus(VerificationStatus.PENDING);
        partner.setRejectionReason(null);
        PartnerOrganization saved = partnerRepository.save(partner);

        PartnerVerificationHistory history = new PartnerVerificationHistory();
        history.setPartner(saved);
        history.setPreviousStatus(VerificationStatus.REJECTED);
        history.setNewStatus(VerificationStatus.PENDING);
        history.setReason("Partner resubmitted updated organization details for review");
        history.setReviewedBy(actorEmail);
        history.setReviewedAt(LocalDateTime.now());
        verificationHistoryRepository.save(history);

        auditService.recordUserAction(
                null,
                actorEmail,
                ENTITY_PARTNER,
                saved.getId(),
                "PARTNER_RESUBMITTED",
                "Partner resubmitted organization '" + saved.getName() + "' for verification");

        return mapToResponse(saved, getHistoryForPartner(saved.getId()));
    }

    @Transactional(readOnly = true)
    public List<PartnerResponseDTO> getAllPartners(VerificationStatus status, String search) {
        String normalizedSearch = trimToNull(search);
        return partnerRepository.searchPartners(status, normalizedSearch).stream()
                .map(partner -> mapToResponse(partner, getHistoryForPartner(partner.getId())))
                .toList();
    }

    @Transactional(readOnly = true)
    public PartnerResponseDTO getPartnerById(Long id) {
        PartnerOrganization partner = findPartnerOrThrow(id);
        return mapToResponse(partner, getHistoryForPartner(id));
    }

    @Transactional(readOnly = true)
    public PartnerResponseDTO getVerificationStatus(Long partnerId) {
        return getMyProfile(partnerId);
    }

    @Transactional
    public PartnerResponseDTO uploadMyCertificate(
            Long partnerId,
            String certificateNumber,
            MultipartFile certificateFile,
            String actorEmail) {
        PartnerOrganization partner = findPartnerOrThrow(partnerId);
        if (certificateNumber != null && !certificateNumber.isBlank()) {
            partner.setCertificateNumber(certificateNumber.trim());
        }
        FileStorageService.StoredFile stored = fileStorageService.storeCertificate(certificateFile);
        partner.setCertificateFileName(stored.originalFilename());
        partner.setCertificateContentType(stored.contentType());
        partner.setCertificateStoragePath(stored.relativePath());

        PartnerOrganization saved = partnerRepository.save(partner);
        auditService.recordUserAction(
                null,
                actorEmail,
                ENTITY_PARTNER,
                saved.getId(),
                "PARTNER_CERTIFICATE_UPLOADED",
                "Uploaded verification certificate '" + saved.getCertificateFileName() + "'");
        return mapToResponse(saved, getHistoryForPartner(saved.getId()));
    }

    @Transactional(readOnly = true)
    public CertificateResource getPartnerCertificate(Long partnerId) {
        PartnerOrganization partner = findPartnerOrThrow(partnerId);
        if (partner.getCertificateStoragePath() == null || partner.getCertificateStoragePath().isBlank()) {
            throw new ResourceNotFoundException("No certificate uploaded for this organization");
        }
        Resource resource = fileStorageService.loadAsResource(partner.getCertificateStoragePath());
        return new CertificateResource(
                resource,
                partner.getCertificateFileName() != null ? partner.getCertificateFileName() : "certificate",
                partner.getCertificateContentType() != null
                        ? partner.getCertificateContentType()
                        : "application/octet-stream");
    }

    public record CertificateResource(Resource resource, String fileName, String contentType) {
    }

    private PartnerOrganization findPartnerOrThrow(Long id) {
        return partnerRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Partner organization not found"));
    }

    private List<PartnerVerificationHistoryDTO> getHistoryForPartner(Long partnerId) {
        return verificationHistoryRepository.findByPartner_IdOrderByReviewedAtDesc(partnerId)
                .stream()
                .map(entry -> new PartnerVerificationHistoryDTO(
                        entry.getId(),
                        entry.getPreviousStatus(),
                        entry.getNewStatus(),
                        entry.getReason(),
                        entry.getReviewedBy(),
                        entry.getReviewedAt()))
                .toList();
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private PartnerResponseDTO mapToResponse(
            PartnerOrganization partner,
            List<PartnerVerificationHistoryDTO> history) {
        PartnerResponseDTO response = new PartnerResponseDTO();
        response.setId(partner.getId());
        response.setName(partner.getName());
        response.setType(partner.getType());
        response.setContactPerson(partner.getContactPerson());
        response.setPhone(partner.getPhone());
        response.setServiceArea(partner.getServiceArea());
        response.setEmail(partner.getEmail());
        response.setRegistrationNumber(partner.getRegistrationNumber());
        response.setDescription(partner.getDescription());
        response.setWebsite(partner.getWebsite());
        response.setVerificationDocumentRef(partner.getVerificationDocumentRef());
        response.setCertificateNumber(partner.getCertificateNumber());
        response.setCertificateFileName(partner.getCertificateFileName());
        response.setHasCertificate(partner.getCertificateStoragePath() != null
                && !partner.getCertificateStoragePath().isBlank());
        response.setVerificationStatus(partner.getVerificationStatus());
        response.setRejectionReason(partner.getRejectionReason());
        response.setReviewedBy(partner.getReviewedBy());
        response.setReviewedAt(partner.getReviewedAt());
        response.setCreatedAt(partner.getCreatedAt());
        response.setUpdatedAt(partner.getUpdatedAt());
        response.setVerificationHistory(history);
        return response;
    }
}
