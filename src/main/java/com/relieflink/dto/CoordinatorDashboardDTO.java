package com.relieflink.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class CoordinatorDashboardDTO {

	private long totalNeeds;
	private long pendingNeeds;
	private long openNeeds;
	private long partiallyFulfilledNeeds;
	private long fulfilledNeeds;
	private long expiredNeeds;
	private long rejectedNeeds;
	private long cancelledNeeds;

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

	private long totalPartners;
	private long verifiedPartners;
	private long pendingPartners;
	private long rejectedPartners;

	private long totalVolunteers;
	private long activeVolunteers;
	private long acceptedVolunteerCount;
	private long inProgressVolunteerCount;

	private long assignedTasks;
	private long acceptedTasks;
	private long pickedUpTasks;
	private long deliveredUnverifiedTasks;
	private long confirmedTasks;
	private long overdueTasks;
	private long declinedTasks;
	private long cancelledTasks;

	private long pendingDeliveryVerification;
	private long awaitingAcknowledgementDeliveries;
	private long underReviewDeliveries;
	private long rejectedDeliveryEvidence;
	private long unresolvedDeliveryDiscrepancies;
	private long verifiedDeliveries;

	private long totalEligibleVerifiedNeeds;
	private BigDecimal averageVerifiedFulfilmentPercentage;
	private BigDecimal fullyFulfilledNeedRate;

	private List<StatusCountDTO> needStatusDistribution;
	private List<CategoryFulfilmentDTO> categoryFulfilment;
	private List<AreaFulfilmentDTO> areaFulfilment;
	private List<NeedDTO> urgentNeeds;
	private List<DispatchResponse> recentOverdueTasks;
	private List<DispatchResponse> recentPendingDeliveries;
	private List<DashboardAttentionDTO> attentionItems;
	private List<DashboardActivityDTO> recentActivities;

	private List<String> assignedAreas;
	private boolean areasAssigned;

	private LocalDateTime generatedAt;
}
