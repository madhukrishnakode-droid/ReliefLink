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
public class VolunteerDashboardDTO {

	private Long volunteerId;
	private String volunteerName;

	private long totalTasks;
	private long assignedTasks;
	private long acceptedTasks;
	private long declinedTasks;
	private long pickedUpTasks;
	private long deliveredTasks;
	private long confirmedTasks;
	private long cancelledTasks;
	private long overdueTasks;
	private long todaysTasks;
	private long upcomingTaskCount;
	private long pendingDeliveryVerification;
	private long rejectedDeliveryEvidence;
	private long unresolvedDiscrepancies;
	private long verifiedDeliveries;

	private List<StatusCountDTO> taskStatusDistribution;
	private List<DispatchResponse> upcomingTasks;
	private List<DispatchResponse> tasksRequiringAction;
	private List<DispatchResponse> recentCompletedDeliveries;
	private List<PeriodActivityDTO> weeklyVerifiedDeliveryActivity;
	private List<DashboardAttentionDTO> attentionItems;

	private LocalDateTime generatedAt;
}
