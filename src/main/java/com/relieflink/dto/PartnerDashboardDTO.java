package com.relieflink.dto;

public record PartnerDashboardDTO(

    String verificationStatus,
    long totalOffers,
    long availableOffers,
    long totalAllocations,
    long activeAllocations,
    long completedAllocations

) {}