package com.sample.reliefLink.partner.dto;


import lombok.Data;

@Data
public class PartnerDashboardResponseDTO {

    private Long partnerId;
    private String partnerName;
    private String verificationStatus;
    private String serviceArea;

    private long totalOffers;
    private long activeOffers;
    private long cancelledOffers;
    private long expiredOffers;
    private long partiallyAllocatedOffers;
    private long fullyAllocatedOffers;
}