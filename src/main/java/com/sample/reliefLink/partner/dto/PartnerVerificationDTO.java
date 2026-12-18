package com.sample.reliefLink.partner.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;
import com.sample.reliefLink.partner.enums.VerificationStatus;
import jakarta.validation.constraints.Size;

@Getter
@Setter
public class PartnerVerificationDTO {

    @NotNull(message = "Verification status is required")
    private VerificationStatus verificationStatus;

    @Size(max = 500, message = "Rejection reason cannot exceed 500 characters")
    private String reason;
}