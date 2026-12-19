package com.relieflink.services;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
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
import com.relieflink.dto.NeedDTO;
import com.relieflink.dto.NeedDetailsDTO;
import com.relieflink.dto.NeedRequest;
import com.relieflink.dto.PagedResponse;
import com.relieflink.dto.QuantitySummaryDTO;
import com.relieflink.exceptions.BadRequestException;
import com.relieflink.exceptions.ConflictException;
import com.relieflink.exceptions.ResourceNotFoundException;
import com.relieflink.models.AidNeed;
import com.relieflink.models.CoordinatorAreaSupport;
import com.relieflink.models.MeasurementUnit;
import com.relieflink.models.NeedStatus;
import com.relieflink.models.NotificationSeverity;
import com.relieflink.models.NotificationType;
import com.relieflink.models.Role;
import com.relieflink.models.UrgencyLevel;
import com.relieflink.models.User;
import com.relieflink.repos.AidNeedRepo;
import com.relieflink.repos.UserRepo;

import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Predicate;

@Service
public class AidNeedServiceImpl implements AidNeedService {

	private static final int MAX_PAGE_SIZE = 50;
	private static final Set<String> ALLOWED_SORT_FIELDS = Set.of("createdAt", "validUntil", "quantity", "urgency");

	@Autowired
	private AidNeedRepo aidNeedRepo;

	@Autowired
	private QuantityAccountingService quantityAccountingService;

	@Autowired
	private UserRepo userRepo;

	@Autowired
	private AuditService auditService;

	@Autowired
	private NotificationService notificationService;

	@Autowired
	private NotificationRecipientService recipientService;

	@Override
	@Transactional
	public NeedDetailsDTO createNeed(String coordinatorEmail, NeedRequest request) {
		User coordinator = loadCoordinator(coordinatorEmail);
		NeedValidationSupport.validateCreateOrFullUpdate(request);
		CoordinatorAreaSupport.requireAreaAccess(
			coordinator,
			request.getArea().trim(),
			"record community needs in this area"
		);

		String category = NeedValidationSupport.validateCategory(request.getCategory());
		MeasurementUnit unit = NeedValidationSupport.validateUnit(request.getUnit());
		BigDecimal quantity = NeedValidationSupport.validateQuantity(request.getQuantity(), unit);
		String householdBand = NeedValidationSupport.validateHouseholdSizeBand(request.getHouseholdSizeBand());

		AidNeed need = new AidNeed();
		need.setCreatedBy(coordinator);
		need.setCategory(category);
		need.setQuantity(quantity);
		need.setUnit(unit.name());
		need.setUrgency(request.getUrgency());
		need.setArea(request.getArea().trim());
		need.setDeliveryLatitude(request.getDeliveryLatitude());
		need.setDeliveryLongitude(request.getDeliveryLongitude());
		need.setHouseholdSizeBand(householdBand);
		need.setDescription(request.getDescription() != null ? request.getDescription().trim() : null);
		need.setValidUntil(request.getValidUntil());
		need.setStatus(NeedStatus.PENDING);

		AidNeed saved = aidNeedRepo.saveAndFlush(need);
		auditService.recordEvent(
			coordinator,
			NeedValidationSupport.ENTITY_TYPE_NEED,
			saved.getId(),
			"NEED_CREATED",
			"Created " + saved.getCategory() + " need (" + saved.getQuantity() + " " + saved.getUnit()
				+ ", urgency " + saved.getUrgency().name() + ") in area '" + saved.getArea() + "' with status PENDING."
		);
		notificationService.notifyUsers(
			recipientService.getCoordinatorsForArea(saved.getArea()),
			NotificationType.NEED_CREATED,
			NotificationSeverity.INFO,
			"New community need recorded",
			"Need #" + saved.getId() + " (" + saved.getCategory() + ", " + saved.getQuantity() + " "
				+ saved.getUnit() + " in " + saved.getArea() + ") is awaiting verification.",
			NeedValidationSupport.ENTITY_TYPE_NEED,
			saved.getId(),
			"NEED_CREATED:" + saved.getId()
		);

		List<AuditEventDTO> history = auditService.getEntityHistory(NeedValidationSupport.ENTITY_TYPE_NEED, saved.getId());
		return NeedValidationSupport.toNeedDetailsDTO(saved, BigDecimal.ZERO, BigDecimal.ZERO, history);
	}

	@Override
	@Transactional(readOnly = true)
	public PagedResponse<NeedDTO> getNeeds(
			String coordinatorEmail,
			String search,
			String category,
			UrgencyLevel urgency,
			NeedStatus status,
			String area,
			LocalDateTime from,
			LocalDateTime to,
			boolean activeOnly,
			int page,
			int size,
			String sort) {
		User coordinator = loadCoordinator(coordinatorEmail);
		if (page < 0) {
			throw new BadRequestException("Page index must be 0 or greater.");
		}
		if (size < 1 || size > MAX_PAGE_SIZE) {
			throw new BadRequestException("Page size must be between 1 and " + MAX_PAGE_SIZE + ".");
		}
		if (from != null && to != null && from.isAfter(to)) {
			throw new BadRequestException("Start date 'from' cannot be after 'to'.");
		}

		List<String> assignedAreaKeys = CoordinatorAreaSupport.normalizedAreaKeys(coordinator);
		if (assignedAreaKeys.isEmpty()) {
			return new PagedResponse<>(List.of(), page, size, 0L, 0, true, true);
		}

		SortSpec sortSpec = parseSort(sort);
		Pageable pageable = sortSpec.urgencySort()
			? PageRequest.of(page, size)
			: PageRequest.of(page, size, Sort.by(sortSpec.direction(), sortSpec.field()));

		String normalizedCategory = (category != null && !category.isBlank())
			? NeedValidationSupport.validateCategory(category)
			: null;

		Specification<AidNeed> spec = buildFilterSpecification(
			assignedAreaKeys,
			search,
			normalizedCategory,
			urgency,
			status,
			area,
			from,
			to,
			activeOnly,
			LocalDateTime.now(),
			sortSpec
		);

		Page<AidNeed> resultPage = aidNeedRepo.findAll(spec, pageable);
		List<NeedDTO> content = resultPage.getContent().stream()
			.map(NeedValidationSupport::toNeedDTO)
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
	public NeedDetailsDTO getNeedById(String coordinatorEmail, Long id) {
		User coordinator = loadCoordinator(coordinatorEmail);
		AidNeed need = aidNeedRepo.findDetailsById(id)
			.orElseThrow(() -> new ResourceNotFoundException("Community need not found with id: " + id));
		CoordinatorAreaSupport.requireAreaAccess(coordinator, need.getArea(), "view community need details");
		QuantitySummaryDTO summary = quantityAccountingService.getNeedQuantitySummary(need);
		List<AuditEventDTO> history = auditService.getEntityHistory(NeedValidationSupport.ENTITY_TYPE_NEED, need.getId());
		return NeedValidationSupport.toNeedDetailsDTO(
			need,
			summary.getActiveReservedQuantity(),
			summary.getVerifiedDeliveredQuantity(),
			history
		);
	}

	@Override
	@Transactional(isolation = Isolation.READ_COMMITTED)
	public NeedDetailsDTO updateNeed(Long id, String coordinatorEmail, NeedRequest request) {
		User coordinator = loadCoordinator(coordinatorEmail);
		AidNeed need = aidNeedRepo.findByIdForUpdate(id)
			.orElseThrow(() -> new ResourceNotFoundException("Community need not found with id: " + id));
		CoordinatorAreaSupport.requireAreaAccess(coordinator, need.getArea(), "update community needs");

		NeedStatus currentStatus = need.getStatus();
		if (currentStatus == NeedStatus.FULFILLED
				|| currentStatus == NeedStatus.REJECTED
				|| currentStatus == NeedStatus.EXPIRED
				|| currentStatus == NeedStatus.CANCELLED) {
			throw new ConflictException("Needs in status " + currentStatus.name() + " cannot be edited.");
		}

		NeedValidationSupport.validateCreateOrFullUpdate(request);
		String reqArea = request.getArea().trim();
		CoordinatorAreaSupport.requireAreaAccess(coordinator, reqArea, "assign community needs to that area");
		String reqCategory = NeedValidationSupport.validateCategory(request.getCategory());
		MeasurementUnit reqUnit = NeedValidationSupport.validateUnit(request.getUnit());
		BigDecimal reqQuantity = NeedValidationSupport.validateQuantity(request.getQuantity(), reqUnit);
		String reqHouseholdBand = NeedValidationSupport.validateHouseholdSizeBand(request.getHouseholdSizeBand());
		String reqDescription = request.getDescription() != null ? request.getDescription().trim() : null;

		if (currentStatus == NeedStatus.PENDING) {
			need.setCategory(reqCategory);
			need.setQuantity(reqQuantity);
			need.setUnit(reqUnit.name());
			need.setUrgency(request.getUrgency());
			need.setArea(reqArea);
			need.setDeliveryLatitude(request.getDeliveryLatitude());
			need.setDeliveryLongitude(request.getDeliveryLongitude());
			need.setHouseholdSizeBand(reqHouseholdBand);
			need.setDescription(reqDescription);
			need.setValidUntil(request.getValidUntil());
		} else if (currentStatus == NeedStatus.OPEN) {
			if (hasMaterialChange(need, reqCategory, reqQuantity, reqUnit.name(), reqArea, request.getValidUntil())) {
				throw new ConflictException(
					"Verified OPEN needs cannot change category, quantity, unit, area, or validity deadline. "
					+ "Create a new need if material requirements changed."
				);
			}
			need.setUrgency(request.getUrgency());
			need.setDeliveryLatitude(request.getDeliveryLatitude());
			need.setDeliveryLongitude(request.getDeliveryLongitude());
			need.setHouseholdSizeBand(reqHouseholdBand);
			need.setDescription(reqDescription);
		} else if (currentStatus == NeedStatus.PARTIALLY_FULFILLED
				|| currentStatus == NeedStatus.PARTIALLY_ALLOCATED
				|| currentStatus == NeedStatus.ALLOCATED) {
			if (hasMaterialChange(need, reqCategory, reqQuantity, reqUnit.name(), reqArea, request.getValidUntil())
					|| need.getUrgency() != request.getUrgency()) {
				throw new ConflictException(
					"Needs in status " + currentStatus.name()
					+ " allow only non-material description and household size updates."
				);
			}
			need.setHouseholdSizeBand(reqHouseholdBand);
			need.setDescription(reqDescription);
		}

		AidNeed saved = aidNeedRepo.saveAndFlush(need);
		auditService.recordEvent(
			coordinator,
			NeedValidationSupport.ENTITY_TYPE_NEED,
			saved.getId(),
			"NEED_UPDATED",
			"Updated community need #" + saved.getId() + " while in status " + saved.getStatus().name() + "."
		);

		QuantitySummaryDTO summary = quantityAccountingService.getNeedQuantitySummary(saved);
		List<AuditEventDTO> history = auditService.getEntityHistory(NeedValidationSupport.ENTITY_TYPE_NEED, saved.getId());
		return NeedValidationSupport.toNeedDetailsDTO(
			saved,
			summary.getActiveReservedQuantity(),
			summary.getVerifiedDeliveredQuantity(),
			history
		);
	}

	private boolean hasMaterialChange(
			AidNeed existing,
			String reqCategory,
			BigDecimal reqQuantity,
			String reqUnit,
			String reqArea,
			LocalDateTime reqValidUntil) {
		return !existing.getCategory().equals(reqCategory)
			|| existing.getQuantity().compareTo(reqQuantity) != 0
			|| !existing.getUnit().equals(reqUnit)
			|| !existing.getArea().equals(reqArea)
			|| !Objects.equals(existing.getValidUntil(), reqValidUntil);
	}

	private User loadCoordinator(String email) {
		String normalized = NeedValidationSupport.normalizeEmail(email);
		User user = userRepo.findByEmail(normalized)
			.orElseThrow(() -> new ResourceNotFoundException("Authenticated coordinator user not found."));
		if (user.getRole() != Role.COORDINATOR) {
			throw new AccessDeniedException("Only coordinators can manage community needs.");
		}
		return user;
	}

	private SortSpec parseSort(String rawSort) {
		if (rawSort == null || rawSort.isBlank()) {
			return new SortSpec("createdAt", Sort.Direction.DESC, false);
		}
		String[] parts = rawSort.split(",");
		String field = parts[0].trim();
		if (!ALLOWED_SORT_FIELDS.contains(field)) {
			throw new BadRequestException(
				"Invalid sort field '" + field + "'. Allowed values: createdAt, validUntil, quantity, urgency."
			);
		}
		Sort.Direction direction = Sort.Direction.DESC;
		if (parts.length > 1) {
			String dir = parts[1].trim().toUpperCase(Locale.ROOT);
			if ("ASC".equals(dir)) {
				direction = Sort.Direction.ASC;
			} else if ("DESC".equals(dir)) {
				direction = Sort.Direction.DESC;
			} else {
				throw new BadRequestException("Invalid sort direction. Use 'asc' or 'desc'.");
			}
		}
		return new SortSpec(field, direction, "urgency".equals(field));
	}

	private Specification<AidNeed> buildFilterSpecification(
			List<String> assignedAreaKeys,
			String search,
			String category,
			UrgencyLevel urgency,
			NeedStatus status,
			String area,
			LocalDateTime from,
			LocalDateTime to,
			boolean activeOnly,
			LocalDateTime now,
			SortSpec sortSpec) {
		return (root, query, cb) -> {
			List<Predicate> predicates = new ArrayList<>();
			predicates.add(cb.lower(cb.trim(root.get("area"))).in(assignedAreaKeys));

			if (search != null && !search.isBlank()) {
				String trimmed = search.trim();
				String pattern = "%" + trimmed.toLowerCase(Locale.ROOT) + "%";
				List<Predicate> searchOr = new ArrayList<>();
				searchOr.add(cb.like(cb.lower(root.get("area")), pattern));
				searchOr.add(cb.like(cb.lower(root.get("description")), pattern));
				try {
					Long searchId = Long.parseLong(trimmed);
					searchOr.add(cb.equal(root.get("id"), searchId));
				} catch (NumberFormatException ignored) {
				}
				predicates.add(cb.or(searchOr.toArray(new Predicate[0])));
			}

			if (category != null) {
				predicates.add(cb.equal(root.get("category"), category));
			}
			if (urgency != null) {
				predicates.add(cb.equal(root.get("urgency"), urgency));
			}
			if (status != null) {
				predicates.add(cb.equal(root.get("status"), status));
			} else if (activeOnly) {
				predicates.add(root.get("status").in(
					NeedStatus.OPEN,
					NeedStatus.PARTIALLY_FULFILLED,
					NeedStatus.PARTIALLY_ALLOCATED,
					NeedStatus.ALLOCATED
				));
				predicates.add(cb.or(
					cb.isNull(root.get("validUntil")),
					cb.greaterThan(root.get("validUntil"), now)
				));
			}
			if (area != null && !area.isBlank()) {
				String areaPattern = "%" + area.trim().toLowerCase(Locale.ROOT) + "%";
				predicates.add(cb.like(cb.lower(root.get("area")), areaPattern));
			}
			if (from != null) {
				predicates.add(cb.greaterThanOrEqualTo(root.get("createdAt"), from));
			}
			if (to != null) {
				predicates.add(cb.lessThanOrEqualTo(root.get("createdAt"), to));
			}

			if (sortSpec.urgencySort()
					&& query.getResultType() != Long.class
					&& query.getResultType() != long.class) {
				Expression<Integer> urgencyRank = cb.<UrgencyLevel, Integer>selectCase(root.<UrgencyLevel>get("urgency"))
					.when(UrgencyLevel.CRITICAL, 4)
					.when(UrgencyLevel.HIGH, 3)
					.when(UrgencyLevel.MEDIUM, 2)
					.when(UrgencyLevel.LOW, 1)
					.otherwise(0);
				query.orderBy(
					sortSpec.direction() == Sort.Direction.DESC ? cb.desc(urgencyRank) : cb.asc(urgencyRank),
					cb.desc(root.get("createdAt"))
				);
			}

			return cb.and(predicates.toArray(new Predicate[0]));
		};
	}

	private record SortSpec(String field, Sort.Direction direction, boolean urgencySort) {
	}
}
