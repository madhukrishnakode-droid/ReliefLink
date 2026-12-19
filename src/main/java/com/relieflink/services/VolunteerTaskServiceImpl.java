package com.relieflink.services;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import com.relieflink.dto.AuditEventDTO;
import com.relieflink.dto.DispatchDetailsDTO;
import com.relieflink.dto.DispatchResponse;
import com.relieflink.dto.PagedResponse;
import com.relieflink.dto.TaskDeclineRequest;
import com.relieflink.exceptions.BadRequestException;
import com.relieflink.exceptions.ConflictException;
import com.relieflink.exceptions.ResourceNotFoundException;
import com.relieflink.models.Allocation;
import com.relieflink.models.AllocationStatus;
import com.relieflink.models.DispatchStatus;
import com.relieflink.models.DispatchTask;
import com.relieflink.models.NotificationSeverity;
import com.relieflink.models.NotificationType;
import com.relieflink.models.ResourceOffer;
import com.relieflink.models.Role;
import com.relieflink.models.User;
import com.relieflink.repos.DispatchTaskRepo;
import com.relieflink.repos.UserRepo;

import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.Predicate;

@Service
public class VolunteerTaskServiceImpl implements VolunteerTaskService {

	private static final int MAX_PAGE_SIZE = 50;
	private static final Set<String> ALLOWED_SORT_FIELDS = Set.of(
		"priority",
		"plannedPickupAt",
		"plannedDeliveryAt",
		"assignedAt",
		"status"
	);

	@Autowired
	private DispatchTaskRepo dispatchTaskRepo;

	@Autowired
	private UserRepo userRepo;

	@Autowired
	private AuditService auditService;

	@Autowired
	private NotificationService notificationService;

	@Autowired
	private NotificationRecipientService recipientService;

	@Autowired
	private TrackingSessionService trackingSessionService;

	@Override
	@Transactional(readOnly = true)
	public PagedResponse<DispatchResponse> getMyTasks(
			String volunteerEmail,
			String search,
			DispatchStatus status,
			LocalDate plannedDate,
			Boolean overdue,
			boolean upcoming,
			int page,
			int size,
			String sort) {
		User volunteer = loadVolunteer(volunteerEmail);
		if (page < 0) {
			throw new BadRequestException("Page index must be 0 or greater.");
		}
		if (size < 1 || size > MAX_PAGE_SIZE) {
			throw new BadRequestException("Page size must be between 1 and " + MAX_PAGE_SIZE + ".");
		}

		SortSpec sortSpec = parseSort(sort);
		Pageable pageable = sortSpec.prioritySort()
			? PageRequest.of(page, size)
			: PageRequest.of(page, size, Sort.by(sortSpec.direction(), sortSpec.field()));

		LocalDateTime now = LocalDateTime.now();
		Specification<DispatchTask> spec = buildVolunteerTaskSpecification(
			volunteer.getId(),
			search,
			status,
			plannedDate,
			overdue,
			upcoming,
			now,
			sortSpec
		);

		Page<DispatchTask> resultPage = dispatchTaskRepo.findAll(spec, pageable);
		List<DispatchResponse> content = resultPage.getContent().stream()
			.map(task -> DispatchSupport.toResponse(task, now))
			.toList();

		return new PagedResponse<>(
			content,
			resultPage.getNumber(),
			resultPage.getSize(),
			resultPage.getTotalElements(),
			resultPage.getTotalPages(),
			resultPage.isFirst(),
			resultPage.isLast()
		);
	}

	@Override
	@Transactional(readOnly = true)
	public DispatchDetailsDTO getMyTaskById(String volunteerEmail, Long id) {
		User volunteer = loadVolunteer(volunteerEmail);
		DispatchTask task = dispatchTaskRepo.findOwnedDetailsById(id, volunteer.getId())
			.orElseThrow(() -> new ResourceNotFoundException("Assigned dispatch task not found with id: " + id));
		List<AuditEventDTO> history = auditService.getEntityHistory(DispatchSupport.ENTITY_TYPE_DISPATCH, id);
		return DispatchSupport.toDetailsDTO(task, history, true, LocalDateTime.now());
	}

	@Override
	@Transactional(isolation = Isolation.READ_COMMITTED)
	public DispatchDetailsDTO acceptTask(String volunteerEmail, Long id) {
		User volunteer = loadVolunteer(volunteerEmail);
		DispatchTask task = dispatchTaskRepo.findByIdForUpdate(id)
			.orElseThrow(() -> new ResourceNotFoundException("Dispatch task not found with id: " + id));

		if (task.getVolunteer() == null || !task.getVolunteer().getId().equals(volunteer.getId())) {
			throw new AccessDeniedException("You are not assigned to dispatch task #" + id + ".");
		}
		if (task.getStatus() == DispatchStatus.ACCEPTED) {
			throw new ConflictException("Dispatch task #" + id + " has already been accepted.");
		}
		if (task.getStatus() != DispatchStatus.ASSIGNED) {
			throw new ConflictException(
				"Only ASSIGNED tasks can be accepted. Current status: " + task.getStatus().name() + "."
			);
		}

		Allocation allocation = task.getAllocation();
		if (allocation.getStatus() != AllocationStatus.DISPATCHED && allocation.getStatus() != AllocationStatus.RESERVED) {
			throw new ConflictException(
				"Underlying allocation #" + allocation.getId() + " is no longer active (status: "
				+ allocation.getStatus().name() + ")."
			);
		}

		LocalDateTime now = LocalDateTime.now();
		LocalDateTime deadline = DispatchSupport.effectiveDeliveryDeadline(task);
		if (deadline != null && !deadline.isAfter(now)) {
			throw new ConflictException(
				"Planned delivery deadline for task #" + id + " has passed. Request coordinator rescheduling before accepting."
			);
		}

		task.setStatus(DispatchStatus.ACCEPTED);
		task.setAcceptedAt(now);
		DispatchTask saved = dispatchTaskRepo.saveAndFlush(task);

		var trackingSession = trackingSessionService.startSessionOnAccept(saved, volunteer, now);

		auditService.recordEvent(
			volunteer,
			DispatchSupport.ENTITY_TYPE_DISPATCH,
			saved.getId(),
			"TASK_ACCEPTED",
			"Volunteer #" + volunteer.getId() + " (" + volunteer.getName()
				+ ") accepted Dispatch #" + saved.getId() + "."
		);
		notificationService.notifyUsers(
			recipientService.getCoordinatorsForArea(saved.getAllocation().getNeed().getArea()),
			NotificationType.TASK_ACCEPTED,
			NotificationSeverity.INFO,
			"Volunteer accepted dispatch task",
			"Volunteer " + volunteer.getName() + " accepted Dispatch #" + saved.getId() + ".",
			DispatchSupport.ENTITY_TYPE_DISPATCH,
			saved.getId(),
			"TASK_ACCEPTED:" + saved.getId() + ":v" + volunteer.getId() + ":" + System.nanoTime()
		);

		DispatchTask refreshed = dispatchTaskRepo.findDetailsById(saved.getId()).orElse(saved);
		List<AuditEventDTO> history = auditService.getEntityHistory(DispatchSupport.ENTITY_TYPE_DISPATCH, saved.getId());
		DispatchDetailsDTO dto = DispatchSupport.toDetailsDTO(refreshed, history, true, LocalDateTime.now());
		dto.setTrackingSessionId(trackingSession.getId());
		dto.setTrackingStatus(trackingSession.getStatus());
		return dto;
	}

	@Override
	@Transactional(isolation = Isolation.READ_COMMITTED)
	public DispatchDetailsDTO declineTask(String volunteerEmail, Long id, TaskDeclineRequest request) {
		User volunteer = loadVolunteer(volunteerEmail);
		if (request == null || request.getReason() == null || request.getReason().isBlank()) {
			throw new BadRequestException("Decline reason is required.");
		}
		String reason = request.getReason().trim();

		DispatchTask task = dispatchTaskRepo.findByIdForUpdate(id)
			.orElseThrow(() -> new ResourceNotFoundException("Dispatch task not found with id: " + id));

		if (task.getVolunteer() == null || !task.getVolunteer().getId().equals(volunteer.getId())) {
			throw new AccessDeniedException("You are not assigned to dispatch task #" + id + ".");
		}
		if (task.getStatus() != DispatchStatus.ASSIGNED) {
			throw new ConflictException(
				"Only ASSIGNED tasks can be declined directly by a volunteer. Current status: "
				+ task.getStatus().name() + "."
			);
		}

		LocalDateTime now = LocalDateTime.now();
		task.setStatus(DispatchStatus.DECLINED);
		task.setDeclinedAt(now);
		task.setDeclineReason(reason);
		DispatchTask saved = dispatchTaskRepo.saveAndFlush(task);

		auditService.recordEvent(
			volunteer,
			DispatchSupport.ENTITY_TYPE_DISPATCH,
			saved.getId(),
			"TASK_DECLINED",
			"Volunteer #" + volunteer.getId() + " (" + volunteer.getName()
				+ ") declined Dispatch #" + saved.getId() + ". Reason: " + reason
		);
		notificationService.notifyUsers(
			recipientService.getCoordinatorsForArea(saved.getAllocation().getNeed().getArea()),
			NotificationType.TASK_DECLINED,
			NotificationSeverity.WARNING,
			"Volunteer declined dispatch task",
			"Volunteer " + volunteer.getName() + " declined Dispatch #" + saved.getId() + ". Reason: " + reason,
			DispatchSupport.ENTITY_TYPE_DISPATCH,
			saved.getId(),
			"TASK_DECLINED:" + saved.getId() + ":v" + volunteer.getId() + ":" + System.nanoTime()
		);

		DispatchTask refreshed = dispatchTaskRepo.findDetailsById(saved.getId()).orElse(saved);
		List<AuditEventDTO> history = auditService.getEntityHistory(DispatchSupport.ENTITY_TYPE_DISPATCH, saved.getId());
		return DispatchSupport.toDetailsDTO(refreshed, history, true, LocalDateTime.now());
	}

	private Specification<DispatchTask> buildVolunteerTaskSpecification(
			Long volunteerId,
			String search,
			DispatchStatus status,
			LocalDate plannedDate,
			Boolean overdue,
			boolean upcoming,
			LocalDateTime now,
			SortSpec sortSpec) {
		return (root, query, cb) -> {
			List<Predicate> predicates = new ArrayList<>();
			Join<DispatchTask, Allocation> allocJoin = root.join("allocation");
			Join<Allocation, ResourceOffer> offerJoin = allocJoin.join("offer");

			predicates.add(cb.equal(root.get("volunteer").get("id"), volunteerId));

			if (search != null && !search.isBlank()) {
				String trimmed = search.trim();
				String pattern = "%" + trimmed.toLowerCase(Locale.ROOT) + "%";
				List<Predicate> searchOr = new ArrayList<>();
				searchOr.add(cb.like(cb.lower(offerJoin.get("resourceName")), pattern));
				try {
					Long parsedId = Long.parseLong(trimmed);
					searchOr.add(cb.equal(root.get("id"), parsedId));
				} catch (NumberFormatException ignored) {
				}
				predicates.add(cb.or(searchOr.toArray(new Predicate[0])));
			}

			if (status != null) {
				predicates.add(cb.equal(root.get("status"), status));
			}

			Expression<LocalDateTime> effectiveDelivery = cb.coalesce(
				root.<LocalDateTime>get("plannedDeliveryAt"),
				root.<LocalDateTime>get("plannedAt")
			);

			if (upcoming && status == null) {
				predicates.add(root.get("status").in(DispatchStatus.ASSIGNED, DispatchStatus.ACCEPTED));
				predicates.add(cb.or(
					cb.isNull(effectiveDelivery),
					cb.greaterThanOrEqualTo(effectiveDelivery, now)
				));
			}

			if (plannedDate != null) {
				LocalDateTime dayStart = plannedDate.atStartOfDay();
				LocalDateTime dayEnd = plannedDate.atTime(LocalTime.MAX);
				predicates.add(cb.or(
					cb.between(root.get("plannedPickupAt"), dayStart, dayEnd),
					cb.between(effectiveDelivery, dayStart, dayEnd)
				));
			}

			if (overdue != null) {
				Predicate isOverduePred = cb.and(
					root.get("status").in(DispatchSupport.ACTIVE_DISPATCH_STATUSES),
					cb.lessThan(effectiveDelivery, now)
				);
				predicates.add(Boolean.TRUE.equals(overdue) ? isOverduePred : cb.not(isOverduePred));
			}

			if (sortSpec.prioritySort()
					&& query.getResultType() != Long.class
					&& query.getResultType() != long.class) {
				Expression<Integer> statusRank = cb.<DispatchStatus, Integer>selectCase(root.<DispatchStatus>get("status"))
					.when(DispatchStatus.ASSIGNED, 1)
					.when(DispatchStatus.ACCEPTED, 2)
					.when(DispatchStatus.PICKED_UP, 3)
					.when(DispatchStatus.DELIVERED, 4)
					.when(DispatchStatus.CONFIRMED, 5)
					.when(DispatchStatus.DECLINED, 6)
					.when(DispatchStatus.CANCELLED, 7)
					.otherwise(8);
				query.orderBy(
					cb.asc(statusRank),
					cb.asc(effectiveDelivery),
					cb.desc(root.get("assignedAt"))
				);
			}

			return cb.and(predicates.toArray(new Predicate[0]));
		};
	}

	private User loadVolunteer(String email) {
		String normalized = DispatchSupport.normalizeEmail(email);
		User user = userRepo.findByEmail(normalized)
			.orElseThrow(() -> new ResourceNotFoundException("Authenticated volunteer user not found."));
		if (user.getRole() != Role.VOLUNTEER) {
			throw new AccessDeniedException("Only users with the VOLUNTEER role can access volunteer tasks.");
		}
		return user;
	}

	private SortSpec parseSort(String rawSort) {
		if (rawSort == null || rawSort.isBlank()) {
			return new SortSpec("priority", Sort.Direction.ASC, true);
		}
		String[] parts = rawSort.split(",");
		String field = parts[0].trim();
		if (!ALLOWED_SORT_FIELDS.contains(field)) {
			throw new BadRequestException(
				"Invalid sort field '" + field + "'. Allowed fields: " + String.join(", ", ALLOWED_SORT_FIELDS) + "."
			);
		}
		if ("priority".equals(field)) {
			return new SortSpec("priority", Sort.Direction.ASC, true);
		}
		Sort.Direction dir = ("plannedPickupAt".equals(field) || "plannedDeliveryAt".equals(field))
			? Sort.Direction.ASC
			: Sort.Direction.DESC;
		if (parts.length > 1 && !parts[1].isBlank()) {
			String rawDir = parts[1].trim().toUpperCase(Locale.ROOT);
			if ("ASC".equals(rawDir)) {
				dir = Sort.Direction.ASC;
			} else if ("DESC".equals(rawDir)) {
				dir = Sort.Direction.DESC;
			} else {
				throw new BadRequestException("Invalid sort direction '" + parts[1] + "'. Allowed: asc, desc.");
			}
		}
		return new SortSpec(field, dir, false);
	}

	private record SortSpec(String field, Sort.Direction direction, boolean prioritySort) {
	}
}
