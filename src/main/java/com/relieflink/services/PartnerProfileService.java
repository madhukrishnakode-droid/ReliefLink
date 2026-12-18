package com.relieflink.services;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.relieflink.dto.PartnerRequest;
import com.relieflink.models.*;
import com.relieflink.repos.*;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class PartnerProfileService {

    private final PartnerRepo partnerRepo;

    private final UserRepo userRepo;

    private final AuditEventRepo auditRepo;

    @Transactional
    public Long registerPartner(
            String email,
            PartnerRequest request) {

        User user = userRepo.findByEmail(email)
            .orElseThrow(() ->
                new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "User not found"
                )
            );

        if (partnerRepo.findByUserEmail(email)
                       .isPresent()) {

            throw new ResponseStatusException(
                HttpStatus.CONFLICT,
                "Partner profile already exists"
            );
        }

        PartnerOrganization partner =
            new PartnerOrganization();

        partner.setUser(user);
        partner.setName(request.getName());
        partner.setType(request.getType());
        partner.setContactPerson(
            request.getContactPerson()
        );
        partner.setContactNumber(
            request.getContactNumber()
        );
        partner.setServiceArea(
            request.getServiceArea()
        );
        partner.setVerificationStatus("PENDING");

        partnerRepo.save(partner);

        auditRepo.save(
            new AuditEvent(
                user,
                "PARTNER",
                partner.getId(),
                "PARTNER_REGISTERED",
                "Partner profile created"
            )
        );

        return partner.getId();
    }
}