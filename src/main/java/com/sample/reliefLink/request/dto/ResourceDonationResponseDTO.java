package com.sample.reliefLink.request.dto;

import com.sample.reliefLink.offer.enums.ResourceCategory;
import com.sample.reliefLink.request.enums.DonationStatus;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Setter
public class ResourceDonationResponseDTO {
    private Long id;
    private Long requestId;
    private String requestTitle;
    private String requestPlace;
    private String disasterType;
    private ResourceCategory category;
    private Long partnerId;
    private String partnerName;
    private Long offerId;
    private BigDecimal donatedQuantity;
    private String unit;
    private String notes;
    private String volunteerName;
    private DonationStatus status;
    private boolean hasProofImage;
    private String proofImageFileName;
    private String proofNotes;
    private String proofUploadedBy;
    private LocalDateTime proofUploadedAt;
    private LocalDateTime createdAt;
}
