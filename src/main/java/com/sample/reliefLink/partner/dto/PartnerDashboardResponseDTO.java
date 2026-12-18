package com.sample.reliefLink.partner.dto;

import com.sample.reliefLink.offer.dto.ResourceOfferResponseDTO;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
public class PartnerDashboardResponseDTO {

    private Long partnerId;
    private String partnerName;
    private String verificationStatus;
    private String serviceArea;
    private String rejectionReason;

    private long totalOffers;
    private long activeOffers;
    private long cancelledOffers;
    private long expiredOffers;
    private long partiallyAllocatedOffers;
    private long fullyAllocatedOffers;

    private List<ResourceOfferResponseDTO> recentOffers;
    private List<ResourceOfferResponseDTO> upcomingExpirations;
    private IntegrationMetricsDTO integrationMetrics;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class IntegrationMetricsDTO {
        private boolean allocationModuleConnected;
        private boolean dispatchModuleConnected;
        private Long totalAllocations;
        private Long pendingDispatches;
        private Long completedDeliveries;
        private String statusNote;
    }
}
