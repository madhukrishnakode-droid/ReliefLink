package com.sample.reliefLink.partner.dto;

import lombok.Getter;
import lombok.Setter;
import java.time.LocalDateTime;
import com.sample.reliefLink.partner.enums.VerificationStatus;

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
    private VerificationStatus verificationStatus;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private String rejectionReason;
}
