package com.sample.reliefLink.partner.service;

import com.sample.reliefLink.auth.AppUser;
import com.sample.reliefLink.auth.AppUserRepository;
import com.sample.reliefLink.auth.Role;
import com.sample.reliefLink.partner.dto.PartnerRequestDTO;
import com.sample.reliefLink.partner.dto.PartnerResponseDTO;
import com.sample.reliefLink.partner.dto.PartnerUpdateDTO;
import com.sample.reliefLink.partner.dto.PartnerVerificationDTO;
import com.sample.reliefLink.partner.entity.PartnerOrganization;
import com.sample.reliefLink.partner.enums.VerificationStatus;
import com.sample.reliefLink.partner.repository.PartnerRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class PartnerService {

    private final PartnerRepository partnerRepository;
    private final AppUserRepository appUserRepository;
    private final PasswordEncoder passwordEncoder;

    public PartnerService(PartnerRepository partnerRepository,
                          AppUserRepository appUserRepository,
                          PasswordEncoder passwordEncoder) {
        this.partnerRepository = partnerRepository;
        this.appUserRepository = appUserRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional
    public PartnerResponseDTO registerPartner(
            PartnerRequestDTO request) {

        String email = request.getEmail().trim().toLowerCase();
        if (partnerRepository.existsByEmailIgnoreCase(email)
                || appUserRepository.existsByEmailIgnoreCase(email)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "An account already exists for this email");
        }

        PartnerOrganization partner = new PartnerOrganization();

        partner.setName(request.getName());
        partner.setType(request.getType());
        partner.setContactPerson(request.getContactPerson());
        partner.setPhone(request.getPhone());
        partner.setServiceArea(request.getServiceArea());
        partner.setEmail(email);
        partner.setVerificationStatus(VerificationStatus.PENDING);

        PartnerOrganization savedPartner = partnerRepository.save(partner);

        AppUser user = new AppUser();
        user.setName(request.getContactPerson());
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode(request.getPassword()));
        user.setRole(Role.PARTNER);
        user.setEnabled(true);
        user.setPartnerId(savedPartner.getId());
        appUserRepository.save(user);

        return mapToResponse(savedPartner);
    }

    @Transactional
    public PartnerResponseDTO verifyPartner(
            Long id, PartnerVerificationDTO request, String reviewerEmail) {

        PartnerOrganization partner = partnerRepository
                .findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Partner organization not found"));

        if (request.getVerificationStatus() == VerificationStatus.PENDING
                || request.getVerificationStatus() == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Select VERIFIED or REJECTED");
        }

        if (partner.getVerificationStatus() != VerificationStatus.PENDING) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Organization has already been reviewed");
        }

        if (request.getVerificationStatus() == VerificationStatus.REJECTED
                && (request.getReason() == null || request.getReason().isBlank())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "A rejection reason is required");
        }

        partner.setVerificationStatus(request.getVerificationStatus());
        partner.setReviewedBy(reviewerEmail);
        partner.setReviewedAt(LocalDateTime.now());
        partner.setRejectionReason(
                request.getVerificationStatus() == VerificationStatus.REJECTED
                        ? request.getReason().trim()
                        : null);

        return mapToResponse(partnerRepository.save(partner));
    }

    @Transactional(readOnly = true)
    public PartnerResponseDTO getMyProfile(Long partnerId) {
        PartnerOrganization partner = partnerRepository
                .findById(partnerId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Partner organization not found"));
        return mapToResponse(partner);
    }

    @Transactional
    public PartnerResponseDTO updateMyProfile(
            Long partnerId, PartnerUpdateDTO request) {
        PartnerOrganization partner = partnerRepository.findById(partnerId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Partner organization not found"));

        if (request.getName() != null) {
            partner.setName(request.getName().trim());
        }
        if (request.getContactPerson() != null) {
            partner.setContactPerson(request.getContactPerson().trim());
        }
        if (request.getPhone() != null) {
            partner.setPhone(request.getPhone().trim());
        }
        if (request.getServiceArea() != null) {
            partner.setServiceArea(request.getServiceArea().trim());
        }
        return mapToResponse(partnerRepository.save(partner));
    }

    @Transactional(readOnly = true)
    public List<PartnerResponseDTO> getAllPartners() {
        return partnerRepository.findAll().stream()
                .map(this::mapToResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public PartnerResponseDTO getPartnerById(Long id) {
        return partnerRepository.findById(id)
                .map(this::mapToResponse)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Partner organization not found"));
    }

    @Transactional(readOnly = true)
    public PartnerResponseDTO getVerificationStatus(Long partnerId) {
        return getMyProfile(partnerId);
    }

    private PartnerResponseDTO mapToResponse(PartnerOrganization partner) {
        PartnerResponseDTO response = new PartnerResponseDTO();
        response.setId(partner.getId());
        response.setName(partner.getName());
        response.setType(partner.getType());
        response.setContactPerson(partner.getContactPerson());
        response.setPhone(partner.getPhone());
        response.setServiceArea(partner.getServiceArea());
        response.setEmail(partner.getEmail());
        response.setVerificationStatus(partner.getVerificationStatus());
        response.setCreatedAt(partner.getCreatedAt());
        response.setUpdatedAt(partner.getUpdatedAt());
        response.setRejectionReason(partner.getRejectionReason());
        return response;
    }
}