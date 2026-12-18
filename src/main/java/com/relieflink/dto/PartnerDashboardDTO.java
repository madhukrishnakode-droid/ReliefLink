package com.relieflink.dto;

import java.time.LocalDateTime;
import java.util.List;

import com.relieflink.models.VerificationStatus;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class PartnerDashboardDTO {

	private boolean organizationProfileExists;
	private boolean verifiedOrganization;
	private Long organizationId;
	private String organizationName;
	private String organizationType;
	private String serviceArea;
	private VerificationStatus verificationStatus;
	private String verificationRemarks;
	private LocalDateTime verifiedAt;

	private long totalOffers;
	private long availableOffers;
	private long scheduledOffers;
	private long exhaustedOffers;
	private long expiredOffers;
	private long withdrawnOffers;

	private long totalAllocations;
	private long activeAllocations;
	private long reservedAllocations;
	private long dispatchedAllocations;
	private long fulfilledAllocations;
	private long cancelledAllocations;

	private long upcomingPickups;
	private long inTransitDeliveries;
	private long pendingDeliveryVerification;
	private long verifiedDeliveries;

	private List<StatusCountDTO> offerStatusDistribution;
	private List<ResourceContributionSummaryDTO> resourceContributionSummaries;
	private List<AllocationResponse> recentAllocations;
	private List<ContributionDTO> recentContributions;
	private List<DashboardAttentionDTO> attentionItems;

	private LocalDateTime generatedAt;
}
