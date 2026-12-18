package com.sample.reliefLink.partner.dto;

import com.sample.reliefLink.partner.enums.VerificationStatus;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.List;

@Getter
@Setter
public class PartnerResponseDTO {
    private Long id;
    private String name;
    private String type;
    private String contactPerson;
    private String phone;
    private String serviceArea;
    private String email;
    private String registrationNumber;
    private String description;
    private String website;
    private String verificationDocumentRef;
    private String certificateNumber;
    private String certificateFileName;
    private boolean hasCertificate;
    private VerificationStatus verificationStatus;
    private String rejectionReason;
    private String reviewedBy;
    private LocalDateTime reviewedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private List<PartnerVerificationHistoryDTO> verificationHistory;
}
