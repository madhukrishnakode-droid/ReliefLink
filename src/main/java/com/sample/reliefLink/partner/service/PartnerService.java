package com.sample.reliefLink.partner.service;


import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.sample.reliefLink.partner.dto.PartnerVerificationDTO;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import com.sample.reliefLink.partner.dto.PartnerRequestDTO;
import com.sample.reliefLink.partner.dto.PartnerResponseDTO;
import com.sample.reliefLink.partner.entity.PartnerOrganization;
import com.sample.reliefLink.partner.enums.VerificationStatus;
import com.sample.reliefLink.partner.repository.PartnerRepository;
import com.sample.reliefLink.partner.dto.PartnerUpdateDTO;
import com.sample.reliefLink.partner.dto.PartnerResponseDTO;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

@Service
public class PartnerService {

    private final PartnerRepository partnerRepository;

    public PartnerService(PartnerRepository partnerRepository) {
        this.partnerRepository = partnerRepository;
    }

    @Transactional
    public PartnerResponseDTO registerPartner(
            PartnerRequestDTO request) {

        PartnerOrganization partner = new PartnerOrganization();

        partner.setName(request.getName());
        partner.setType(request.getType());
        partner.setContactPerson(request.getContactPerson());
        partner.setPhone(request.getPhone());
        partner.setServiceArea(request.getServiceArea());

        partner.setVerificationStatus(
                VerificationStatus.PENDING);

        PartnerOrganization savedPartner =
                partnerRepository.save(partner);

        PartnerResponseDTO response = new PartnerResponseDTO();

        response.setId(savedPartner.getId());
        response.setName(savedPartner.getName());
        response.setType(savedPartner.getType());
        response.setContactPerson(savedPartner.getContactPerson());
        response.setPhone(savedPartner.getPhone());
        response.setServiceArea(savedPartner.getServiceArea());
        response.setVerificationStatus(
                savedPartner.getVerificationStatus());
        response.setCreatedAt(savedPartner.getCreatedAt());

        return response;
    }
    @Transactional
    public PartnerResponseDTO verifyPartner(
            Long id, PartnerVerificationDTO request) {

        PartnerOrganization partner = partnerRepository
                .findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Partner organization not found"));

        if (request.getVerificationStatus() == VerificationStatus.PENDING) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Select VERIFIED or REJECTED");
        }

        if (partner.getVerificationStatus() != VerificationStatus.PENDING) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Organization has already been reviewed");
        }

        partner.setVerificationStatus(
                request.getVerificationStatus());

        PartnerOrganization savedPartner =
                partnerRepository.save(partner);

        PartnerResponseDTO response = new PartnerResponseDTO();

        response.setId(savedPartner.getId());
        response.setName(savedPartner.getName());
        response.setType(savedPartner.getType());
        response.setContactPerson(savedPartner.getContactPerson());
        response.setPhone(savedPartner.getPhone());
        response.setServiceArea(savedPartner.getServiceArea());
        response.setVerificationStatus(
                savedPartner.getVerificationStatus());
        response.setCreatedAt(savedPartner.getCreatedAt());

        return response;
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
}