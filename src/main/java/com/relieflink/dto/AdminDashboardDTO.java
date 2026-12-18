package com.relieflink.dto;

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
public class AdminDashboardDTO {

	private long totalUsers;
	private long activeUsers;
	private long inactiveUsers;

	private long totalOrganizations;
	private long pendingOrganizations;
	private long verifiedOrganizations;
	private long rejectedOrganizations;

	private long totalCoordinators;
	private long pendingCoordinators;
	private long activeCoordinators;
	private long unassignedCoordinators;
	private long totalPartners;
	private long totalVolunteers;

	private long totalNeeds;
	private long openNeeds;
	private long fulfilledNeeds;
	private long totalOffers;
	private long availableOffers;
	private long activeAllocations;
	private long verifiedDeliveries;
	private long pendingDeliveries;
	private long overdueTasks;

	private List<PartnerDetailsDTO> pendingOrganizationPreviews;
	private List<AdminCoordinatorDTO> unassignedCoordinatorPreviews;
	private List<DashboardAttentionDTO> attentionItems;
	private List<DashboardActivityDTO> recentActivity;
	private LocalDateTime generatedAt;
}
