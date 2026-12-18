package com.relieflink.services;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.relieflink.dto.PagedResponse;
import com.relieflink.dto.VolunteerCommitmentDTO;
import com.relieflink.dto.VolunteerSummaryDTO;
import com.relieflink.exceptions.BadRequestException;
import com.relieflink.exceptions.ResourceNotFoundException;
import com.relieflink.models.DispatchStatus;
import com.relieflink.models.DispatchTask;
import com.relieflink.models.Role;
import com.relieflink.models.User;
import com.relieflink.repos.DispatchTaskRepo;
import com.relieflink.repos.UserRepo;

import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;

@Service
public class VolunteerManagementServiceImpl implements VolunteerManagementService {

	private static final int MAX_PAGE_SIZE = 50;
	private static final Set<String> ALLOWED_SORT_FIELDS = Set.of("name", "activeTaskCount", "createdAt");

	@Autowired
	private UserRepo userRepo;

	@Autowired
	private DispatchTaskRepo dispatchTaskRepo;

	@Override
	@Transactional(readOnly = true)
	public PagedResponse<VolunteerSummaryDTO> getVolunteers(
			String search,
			String workload,
			int page,
			int size,
			String sort) {
		if (page < 0) {
			throw new BadRequestException("Page index must be 0 or greater.");
		}
		if (size < 1 || size > MAX_PAGE_SIZE) {
			throw new BadRequestException("Page size must be between 1 and " + MAX_PAGE_SIZE + ".");
		}

		SortSpec sortSpec = parseSort(sort);
		Pageable pageable = sortSpec.activeCountSort()
			? PageRequest.of(page, size)
			: PageRequest.of(page, size, Sort.by(sortSpec.direction(), sortSpec.field()));

		Specification<User> spec = buildVolunteerSpecification(search, workload, sortSpec);
		Page<User> resultPage = userRepo.findAll(spec, pageable);
		List<User> volunteers = resultPage.getContent();

		Map<Long, Map<DispatchStatus, Long>> countsByVolunteer = new HashMap<>();
		if (!volunteers.isEmpty()) {
			List<Long> volunteerIds = volunteers.stream().map(User::getId).toList();
			for (Object[] row : dispatchTaskRepo.countGroupedByVolunteerAndStatus(volunteerIds)) {
				Long vId = (Long) row[0];
				DispatchStatus st = (DispatchStatus) row[1];
				long cnt = ((Number) row[2]).longValue();
				countsByVolunteer.computeIfAbsent(vId, k -> new HashMap<>()).put(st, cnt);
			}
		}

		List<VolunteerSummaryDTO> content = volunteers.stream()
			.map(v -> toSummaryDTO(v, countsByVolunteer.getOrDefault(v.getId(), Map.of()), false))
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
	public VolunteerSummaryDTO getVolunteerSummaryById(Long volunteerId) {
		User volunteer = userRepo.findById(volunteerId)
			.orElseThrow(() -> new ResourceNotFoundException("Volunteer not found with id: " + volunteerId));
		if (volunteer.getRole() != Role.VOLUNTEER) {
			throw new BadRequestException("User #" + volunteerId + " does not have the VOLUNTEER role.");
		}

		Map<DispatchStatus, Long> counts = new HashMap<>();
		for (Object[] row : dispatchTaskRepo.countGroupedByVolunteerAndStatus(List.of(volunteerId))) {
			DispatchStatus st = (DispatchStatus) row[1];
			long cnt = ((Number) row[2]).longValue();
			counts.put(st, cnt);
		}
		return toSummaryDTO(volunteer, counts, true);
	}

	private VolunteerSummaryDTO toSummaryDTO(
			User volunteer,
			Map<DispatchStatus, Long> statusCounts,
			boolean includeCommitments) {
		long assignedCount = statusCounts.getOrDefault(DispatchStatus.ASSIGNED, 0L);
		long acceptedCount = statusCounts.getOrDefault(DispatchStatus.ACCEPTED, 0L);
		long inProgressCount = statusCounts.getOrDefault(DispatchStatus.PICKED_UP, 0L);
		long activeCount = assignedCount + acceptedCount + inProgressCount;

		List<VolunteerCommitmentDTO> commitments = null;
		if (includeCommitments) {
			commitments = dispatchTaskRepo
				.findActiveCommitmentsByVolunteerId(volunteer.getId(), DispatchSupport.ACTIVE_DISPATCH_STATUSES)
				.stream()
				.map(task -> new VolunteerCommitmentDTO(
					task.getId(),
					task.getAllocation().getOffer().getResourceName(),
					task.getAllocation().getOffer().getArea(),
					task.getAllocation().getNeed().getArea(),
					task.getPlannedPickupAt(),
					DispatchSupport.effectiveDeliveryDeadline(task),
					task.getStatus()
				))
				.toList();
		}

		return new VolunteerSummaryDTO(
			volunteer.getId(),
			volunteer.getName(),
			volunteer.getEmail(),
			assignedCount,
			acceptedCount,
			inProgressCount,
			activeCount,
			commitments
		);
	}

	private Specification<User> buildVolunteerSpecification(
			String search,
			String workload,
			SortSpec sortSpec) {
		return (root, query, cb) -> {
			List<Predicate> predicates = new ArrayList<>();
			predicates.add(cb.equal(root.get("role"), Role.VOLUNTEER));
			predicates.add(cb.isTrue(root.get("active")));

			if (search != null && !search.isBlank()) {
				String trimmed = search.trim();
				String pattern = "%" + trimmed.toLowerCase(Locale.ROOT) + "%";
				List<Predicate> searchOr = new ArrayList<>();
				searchOr.add(cb.like(cb.lower(root.get("name")), pattern));
				searchOr.add(cb.like(cb.lower(root.get("email")), pattern));
				try {
					searchOr.add(cb.equal(root.get("id"), Long.parseLong(trimmed)));
				} catch (NumberFormatException ignored) {
				}
				predicates.add(cb.or(searchOr.toArray(new Predicate[0])));
			}

			Subquery<Long> activeCountSubquery = query.subquery(Long.class);
			Root<DispatchTask> dtRoot = activeCountSubquery.from(DispatchTask.class);
			activeCountSubquery.select(cb.count(dtRoot));
			activeCountSubquery.where(
				cb.equal(dtRoot.get("volunteer"), root),
				dtRoot.get("status").in(DispatchSupport.ACTIVE_DISPATCH_STATUSES)
			);

			if (workload != null && !workload.isBlank()) {
				String normalized = workload.trim().toUpperCase(Locale.ROOT);
				switch (normalized) {
					case "IDLE", "AVAILABLE" -> predicates.add(cb.equal(activeCountSubquery, 0L));
					case "ACTIVE" -> predicates.add(cb.greaterThan(activeCountSubquery, 0L));
					case "BUSY" -> predicates.add(cb.greaterThanOrEqualTo(activeCountSubquery, 3L));
					case "ALL" -> {
					}
					default -> throw new BadRequestException(
						"Invalid workload filter '" + workload + "'. Allowed values: ALL, IDLE, ACTIVE, BUSY."
					);
				}
			}

			if (sortSpec.activeCountSort()
					&& query.getResultType() != Long.class
					&& query.getResultType() != long.class) {
				Expression<Long> activeExpr = activeCountSubquery;
				query.orderBy(
					sortSpec.direction() == Sort.Direction.DESC ? cb.desc(activeExpr) : cb.asc(activeExpr),
					cb.asc(root.get("name"))
				);
			}

			return cb.and(predicates.toArray(new Predicate[0]));
		};
	}

	private SortSpec parseSort(String rawSort) {
		if (rawSort == null || rawSort.isBlank()) {
			return new SortSpec("name", Sort.Direction.ASC, false);
		}
		String[] parts = rawSort.split(",");
		String field = parts[0].trim();
		if (!ALLOWED_SORT_FIELDS.contains(field)) {
			throw new BadRequestException(
				"Invalid sort field '" + field + "'. Allowed fields: name, activeTaskCount, createdAt."
			);
		}
		Sort.Direction direction = "activeTaskCount".equals(field) ? Sort.Direction.ASC : Sort.Direction.ASC;
		if ("createdAt".equals(field)) {
			direction = Sort.Direction.DESC;
		}
		if (parts.length > 1 && !parts[1].isBlank()) {
			String dir = parts[1].trim().toUpperCase(Locale.ROOT);
			if ("ASC".equals(dir)) {
				direction = Sort.Direction.ASC;
			} else if ("DESC".equals(dir)) {
				direction = Sort.Direction.DESC;
			} else {
				throw new BadRequestException("Invalid sort direction '" + parts[1] + "'. Allowed values: asc, desc.");
			}
		}
		return new SortSpec(field, direction, "activeTaskCount".equals(field));
	}

	private record SortSpec(String field, Sort.Direction direction, boolean activeCountSort) {
	}
}
