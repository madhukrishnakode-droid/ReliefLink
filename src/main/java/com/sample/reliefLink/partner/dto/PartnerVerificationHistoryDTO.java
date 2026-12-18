package com.sample.reliefLink.partner.dto;

import com.sample.reliefLink.partner.enums.VerificationStatus;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class PartnerVerificationHistoryDTO {
    private Long id;
    private VerificationStatus previousStatus;
    private VerificationStatus newStatus;
    private String reason;
    private String reviewedBy;
    private LocalDateTime reviewedAt;
}
