package com.relieflink.services;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.relieflink.dto.DashboardAttentionDTO;
import com.relieflink.dto.DispatchResponse;
import com.relieflink.dto.PeriodActivityDTO;
import com.relieflink.dto.StatusCountDTO;
import com.relieflink.dto.VolunteerDashboardDTO;
import com.relieflink.exceptions.ResourceNotFoundException;
import com.relieflink.models.DeliveryProof;
import com.relieflink.models.DeliveryVerificationStatus;
import com.relieflink.models.DispatchStatus;
import com.relieflink.models.DispatchTask;
import com.relieflink.models.Role;
import com.relieflink.models.User;
import com.relieflink.repos.DispatchTaskRepo;
import com.relieflink.repos.UserRepo;

@Service
public class VolunteerDashboardServiceImpl implements VolunteerDashboardService {

	private static final int PREVIEW_LIMIT = 5;
	private static final DateTimeFormatter WEEK_LABEL_FORMAT = DateTimeFormatter.ofPattern("MMM d");

	@Autowired
	private UserRepo userRepo;

	@Autowired
	private DispatchTaskRepo dispatchTaskRepo;

	@Override
	@Transactional(readOnly = true)
	public VolunteerDashboardDTO getDashboard(String volunteerEmail) {
		User volunteer = loadVolunteer(volunteerEmail);
		LocalDateTime now = LocalDateTime.now();
		LocalDate today = now.toLocalDate();

		List<DispatchTask> tasks = dispatchTaskRepo.findAllForVolunteerDashboard(volunteer.getId());

		long assignedCount = 0;
		long acceptedCount = 0;
		long declinedCount = 0;
		long pickedUpCount = 0;
		long deliveredCount = 0;
		long confirmedCount = 0;
		long cancelledCount = 0;
		long overdueCount = 0;
		long todaysCount = 0;
		long upcomingCount = 0;
		long pendingVerificationCount = 0;
		long rejectedEvidenceCount = 0;
		long unresolvedDiscrepancyCount = 0;
		long verifiedDeliveriesCount = 0;

		List<DispatchTask> upcomingCandidates = new ArrayList<>();
		List<DispatchTask> actionCandidates = new ArrayList<>();
		List<DispatchTask> completedCandidates = new ArrayList<>();
		List<LocalDateTime> verifiedTimestamps = new ArrayList<>();

		for (DispatchTask task : tasks) {
			DispatchStatus status = task.getStatus();
			DeliveryProof proof = task.getDeliveryProof();
			DeliveryVerificationStatus verifStatus = proof != null ? proof.getVerificationStatus() : null;
			boolean isOverdue = DispatchSupport.isOverdue(task, now);
			LocalDateTime deadline = DispatchSupport.effectiveDeliveryDeadline(task);

			if (status == DispatchStatus.ASSIGNED || status == DispatchStatus.PENDING) {
				assignedCount++;
			} else if (status == DispatchStatus.ACCEPTED) {
				acceptedCount++;
			} else if (status == DispatchStatus.DECLINED) {
				declinedCount++;
			} else if (status == DispatchStatus.PICKED_UP) {
				pickedUpCount++;
			} else if (status == DispatchStatus.DELIVERED) {
				deliveredCount++;
			} else if (status == DispatchStatus.CONFIRMED) {
				confirmedCount++;
			} else if (status == DispatchStatus.CANCELLED) {
				cancelledCount++;
			}

			if (isOverdue) {
				overdueCount++;
			}

			if ((status == DispatchStatus.ASSIGNED
					|| status == DispatchStatus.ACCEPTED
					|| status == DispatchStatus.PICKED_UP
					|| status == DispatchStatus.DELIVERED)
					&& (isSameDate(task.getPlannedPickupAt(), today) || isSameDate(deadline, today))) {
				todaysCount++;
			}

			if ((status == DispatchStatus.ASSIGNED || status == DispatchStatus.ACCEPTED) && !isOverdue) {
				upcomingCount++;
				upcomingCandidates.add(task);
			}

			if (task.isHasDiscrepancy() && !task.isDiscrepancyResolved() && status != DispatchStatus.CANCELLED) {
				unresolvedDiscrepancyCount++;
			}

			boolean isVerified = status == DispatchStatus.CONFIRMED || verifStatus == DeliveryVerificationStatus.VERIFIED;
			if (isVerified) {
				verifiedDeliveriesCount++;
				completedCandidates.add(task);
				LocalDateTime verifiedAt = proof != null && proof.getConfirmedAt() != null
					? proof.getConfirmedAt()
					: task.getDeliveredAt();
				if (verifiedAt != null) {
					verifiedTimestamps.add(verifiedAt);
				}
			} else if (status == DispatchStatus.DELIVERED) {
				pendingVerificationCount++;
				if (verifStatus == DeliveryVerificationStatus.REJECTED) {
					rejectedEvidenceCount++;
				}
			}

			if (isActionableForVolunteer(status, verifStatus)) {
				actionCandidates.add(task);
			}
		}

		// Sort upcoming by nearest schedule
		upcomingCandidates.sort(Comparator
			.comparing((DispatchTask t) -> t.getPlannedPickupAt() != null
				? t.getPlannedPickupAt()
				: DispatchSupport.effectiveDeliveryDeadline(t), Comparator.nullsLast(Comparator.naturalOrder()))
			.thenComparing(DispatchTask::getId));

		// Sort actionable tasks by operational urgency
		actionCandidates.sort(Comparator
			.comparingInt((DispatchTask t) -> actionPriorityRank(t, now))
			.thenComparing(t -> DispatchSupport.effectiveDeliveryDeadline(t), Comparator.nullsLast(Comparator.naturalOrder()))
			.thenComparing(DispatchTask::getId));

		// Sort completed deliveries by most recently verified
		completedCandidates.sort(Comparator
			.comparing((DispatchTask t) -> {
				DeliveryProof p = t.getDeliveryProof();
				return p != null && p.getConfirmedAt() != null ? p.getConfirmedAt() : t.getDeliveredAt();
			}, Comparator.nullsLast(Comparator.reverseOrder()))
			.thenComparing(DispatchTask::getId, Comparator.reverseOrder()));

		List<DispatchResponse> upcomingPreviews = upcomingCandidates.stream()
			.limit(PREVIEW_LIMIT)
			.map(t -> DispatchSupport.toResponse(t, now))
			.toList();
		List<DispatchResponse> actionPreviews = actionCandidates.stream()
			.limit(PREVIEW_LIMIT)
			.map(t -> DispatchSupport.toResponse(t, now))
			.toList();
		List<DispatchResponse> completedPreviews = completedCandidates.stream()
			.limit(PREVIEW_LIMIT)
			.map(t -> DispatchSupport.toResponse(t, now))
			.toList();

		List<StatusCountDTO> distribution = List.of(
			new StatusCountDTO(DispatchStatus.ASSIGNED.name(), "Assigned", assignedCount),
			new StatusCountDTO(DispatchStatus.ACCEPTED.name(), "Accepted", acceptedCount),
			new StatusCountDTO(DispatchStatus.DECLINED.name(), "Declined", declinedCount),
			new StatusCountDTO(DispatchStatus.PICKED_UP.name(), "Picked Up", pickedUpCount),
			new StatusCountDTO(DispatchStatus.DELIVERED.name(), "Delivered", deliveredCount),
			new StatusCountDTO(DispatchStatus.CONFIRMED.name(), "Confirmed", confirmedCount),
			new StatusCountDTO(DispatchStatus.CANCELLED.name(), "Cancelled", cancelledCount)
		);

		List<PeriodActivityDTO> weeklyActivity = buildWeeklyActivity(today, verifiedTimestamps);
		List<DashboardAttentionDTO> attentionItems = buildAttentionItems(
			assignedCount,
			acceptedCount,
			overdueCount,
			pendingVerificationCount,
			rejectedEvidenceCount,
			unresolvedDiscrepancyCount,
			upcomingCandidates,
			now
		);

		VolunteerDashboardDTO dto = new VolunteerDashboardDTO();
		dto.setVolunteerId(volunteer.getId());
		dto.setVolunteerName(volunteer.getName());
		dto.setTotalTasks(tasks.size());
		dto.setAssignedTasks(assignedCount);
		dto.setAcceptedTasks(acceptedCount);
		dto.setDeclinedTasks(declinedCount);
		dto.setPickedUpTasks(pickedUpCount);
		dto.setDeliveredTasks(deliveredCount);
		dto.setConfirmedTasks(confirmedCount);
		dto.setCancelledTasks(cancelledCount);
		dto.setOverdueTasks(overdueCount);
		dto.setTodaysTasks(todaysCount);
		dto.setUpcomingTaskCount(upcomingCount);
		dto.setPendingDeliveryVerification(pendingVerificationCount);
		dto.setRejectedDeliveryEvidence(rejectedEvidenceCount);
		dto.setUnresolvedDiscrepancies(unresolvedDiscrepancyCount);
		dto.setVerifiedDeliveries(verifiedDeliveriesCount);
		dto.setTaskStatusDistribution(distribution);
		dto.setUpcomingTasks(upcomingPreviews);
		dto.setTasksRequiringAction(actionPreviews);
		dto.setRecentCompletedDeliveries(completedPreviews);
		dto.setWeeklyVerifiedDeliveryActivity(weeklyActivity);
		dto.setAttentionItems(attentionItems);
		dto.setGeneratedAt(now);

		return dto;
	}

	private boolean isActionableForVolunteer(DispatchStatus status, DeliveryVerificationStatus verifStatus) {
		return status == DispatchStatus.ASSIGNED
			|| status == DispatchStatus.PENDING
			|| status == DispatchStatus.ACCEPTED
			|| status == DispatchStatus.PICKED_UP
			|| (status == DispatchStatus.DELIVERED && verifStatus != DeliveryVerificationStatus.VERIFIED);
	}

	private int actionPriorityRank(DispatchTask task, LocalDateTime now) {
		DeliveryProof proof = task.getDeliveryProof();
		if (task.getStatus() == DispatchStatus.DELIVERED
				&& proof != null
				&& proof.getVerificationStatus() == DeliveryVerificationStatus.REJECTED) {
			return 1;
		}
		if (DispatchSupport.isOverdue(task, now)) {
			return 2;
		}
		if (task.getStatus() == DispatchStatus.ASSIGNED || task.getStatus() == DispatchStatus.PENDING) {
			return 3;
		}
		if (task.getStatus() == DispatchStatus.PICKED_UP) {
			return 4;
		}
		if (task.getStatus() == DispatchStatus.ACCEPTED) {
			return 5;
		}
		return 6;
	}

	private List<PeriodActivityDTO> buildWeeklyActivity(LocalDate today, List<LocalDateTime> verifiedTimestamps) {
		List<PeriodActivityDTO> periods = new ArrayList<>(4);
		// Four 7-day rolling windows ending today, oldest to newest
		for (int w = 3; w >= 0; w--) {
			LocalDate end = today.minusDays(w * 7L);
			LocalDate start = end.minusDays(6);
			LocalDateTime startDt = start.atStartOfDay();
			LocalDateTime endDt = end.atTime(LocalTime.MAX);
			long count = verifiedTimestamps.stream()
				.filter(ts -> !ts.isBefore(startDt) && !ts.isAfter(endDt))
				.count();
			String label = start.format(WEEK_LABEL_FORMAT) + "–" + end.format(WEEK_LABEL_FORMAT);
			periods.add(new PeriodActivityDTO(start, end, label, count));
		}
		return periods;
	}

	private List<DashboardAttentionDTO> buildAttentionItems(
			long assignedCount,
			long acceptedCount,
			long overdueCount,
			long pendingVerificationCount,
			long rejectedEvidenceCount,
			long unresolvedDiscrepancyCount,
			List<DispatchTask> upcomingCandidates,
			LocalDateTime now) {
		List<DashboardAttentionDTO> items = new ArrayList<>();
		if (rejectedEvidenceCount > 0) {
			items.add(new DashboardAttentionDTO(
				"REJECTED_EVIDENCE",
				"Rejected Delivery Evidence",
				rejectedEvidenceCount + " delivery(ies) require corrected proof resubmission.",
				rejectedEvidenceCount,
				"CRITICAL",
				"/volunteer/tasks?status=DELIVERED"
			));
		}
		if (overdueCount > 0) {
			items.add(new DashboardAttentionDTO(
				"OVERDUE_TASKS",
				"Overdue Dispatch Tasks",
				overdueCount + " task(s) passed planned delivery deadline.",
				overdueCount,
				"CRITICAL",
				"/volunteer/tasks?overdue=true"
			));
		}
		if (assignedCount > 0) {
			items.add(new DashboardAttentionDTO(
				"AWAITING_ACCEPTANCE",
				"New Assignments Awaiting Acceptance",
				assignedCount + " assigned task(s) awaiting your acceptance or decline.",
				assignedCount,
				"HIGH",
				"/volunteer/tasks?status=ASSIGNED"
			));
		}
		long pickupsSoon = upcomingCandidates.stream()
			.filter(t -> t.getStatus() == DispatchStatus.ACCEPTED
				&& t.getPlannedPickupAt() != null
				&& !t.getPlannedPickupAt().isAfter(now.plusHours(24)))
			.count();
		if (pickupsSoon > 0) {
			items.add(new DashboardAttentionDTO(
				"UPCOMING_PICKUPS",
				"Upcoming Pickups (24h)",
				pickupsSoon + " accepted task(s) scheduled for pickup within 24 hours.",
				pickupsSoon,
				"MEDIUM",
				"/volunteer/tasks?status=ACCEPTED"
			));
		} else if (acceptedCount > 0) {
			items.add(new DashboardAttentionDTO(
				"ACCEPTED_AWAITING_PICKUP",
				"Accepted Tasks Ready for Pickup",
				acceptedCount + " accepted task(s) ready for physical pickup confirmation.",
				acceptedCount,
				"LOW",
				"/volunteer/tasks?status=ACCEPTED"
			));
		}
		if (pendingVerificationCount > 0) {
			items.add(new DashboardAttentionDTO(
				"PENDING_VERIFICATION",
				"Deliveries Pending Verification",
				pendingVerificationCount + " delivered task(s) awaiting recipient acknowledgement code or coordinator review.",
				pendingVerificationCount,
				"MEDIUM",
				"/volunteer/tasks?status=DELIVERED"
			));
		}
		if (unresolvedDiscrepancyCount > 0) {
			items.add(new DashboardAttentionDTO(
				"UNRESOLVED_DISCREPANCY",
				"Unresolved Delivery Discrepancies",
				unresolvedDiscrepancyCount + " task(s) have discrepancy reports under coordinator review.",
				unresolvedDiscrepancyCount,
				"HIGH",
				"/volunteer/tasks?status=DELIVERED"
			));
		}
		return items;
	}

	private boolean isSameDate(LocalDateTime value, LocalDate target) {
		return value != null && value.toLocalDate().equals(target);
	}

	private User loadVolunteer(String email) {
		User user = userRepo.findByEmail(DispatchSupport.normalizeEmail(email))
			.orElseThrow(() -> new ResourceNotFoundException("Authenticated volunteer user not found."));
		if (user.getRole() != Role.VOLUNTEER) {
			throw new AccessDeniedException("Only volunteers can access the volunteer dashboard.");
		}
		return user;
	}
}
