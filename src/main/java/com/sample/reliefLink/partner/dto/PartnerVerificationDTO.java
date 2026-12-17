package com.sample.reliefLink.partner.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;
import com.sample.reliefLink.partner.enums.VerificationStatus;

@Getter
@Setter
public class PartnerVerificationDTO {

    @NotNull(message = "Verification status is required")
    private VerificationStatus verificationStatus;
}