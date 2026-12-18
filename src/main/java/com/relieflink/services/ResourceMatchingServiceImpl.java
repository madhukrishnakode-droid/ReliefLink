package com.relieflink.services;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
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
import org.springframework.transaction.annotation.Transactional;

import com.relieflink.dto.MatchingNeedDTO;
import com.relieflink.dto.MatchingOfferDTO;
import com.relieflink.dto.PagedResponse;
import com.relieflink.dto.QuantitySummaryDTO;
import com.relieflink.exceptions.BadRequestException;
import com.relieflink.exceptions.ConflictException;
import com.relieflink.exceptions.ResourceNotFoundException;
import com.relieflink.models.AidNeed;
import com.relieflink.models.Allocation;
import com.relieflink.models.AllocationStatus;
import com.relieflink.models.CoordinatorAreaSupport;
import com.relieflink.models.NeedStatus;
import com.relieflink.models.OfferStatus;
import com.relieflink.models.PartnerOrganization;
import com.relieflink.models.ResourceOffer;
import com.relieflink.models.Role;
import com.relieflink.models.UrgencyLevel;
import com.relieflink.models.User;
import com.relieflink.models.VerificationStatus;
import com.relieflink.repos.AidNeedRepo;
import com.relieflink.repos.ResourceOfferRepo;
import com.relieflink.repos.UserRepo;

import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;

@Service
public class ResourceMatchingServiceImpl implements ResourceMatchingService {

	private static final int MAX_PAGE_SIZE = 50;
	private static final Set<String> ALLOWED_SORT_FIELDS = Set.of("priority", "urgency", "validUntil", "createdAt", "quantity");
	private static final List<OfferStatus> ALLOCATABLE_OFFER_STATUSES = List.of(
		OfferStatus.AVAILABLE,
		OfferStatus.PARTIALLY_ALLOCATED
	);

	@Autowired
	private AidNeedRepo aidNeedRepo;

	@Autowired
	private ResourceOfferRepo resourceOfferRepo;

	@Autowired
	private QuantityAccountingService quantityAccountingService;

	@Autowired
	private UserRepo userRepo;

	@Override
	@Transactional(readOnly = true)
	public PagedResponse<MatchingNeedDTO> getEligibleNeeds(
			String coordinatorEmail,
			String search,
			String category,
			String area,
			UrgencyLevel urgency,
			String unit,
			int page,
			int size,
			String sort) {
		User coordinator = loadCoordinator(coordinatorEmail);
		validatePagination(page, size);

		List<String> assignedAreaKeys = CoordinatorAreaSupport.normalizedAreaKeys(coordinator);
		if (assignedAreaKeys.isEmpty()) {
			return new PagedResponse<>(List.of(), page, size, 0L, 0, true, true);
		}

		String normalizedCategory = (category != null && !category.isBlank())
			? NeedValidationSupport.validateCategory(category)
			: null;
		String normalizedUnit = (unit != null && !unit.isBlank())
			? NeedValidationSupport.validateUnit(unit).name()
			: null;

		SortSpec sortSpec = parseNeedSort(sort);
		Pageable pageable = sortSpec.prioritySort()
			? PageRequest.of(page, size)
			: PageRequest.of(page, size, Sort.by(sortSpec.direction(), sortSpec.field()));

		LocalDateTime now = LocalDateTime.now();
		Specification<AidNeed> spec = buildEligibleNeedsSpecification(
			assignedAreaKeys,
			search,
			normalizedCategory,
			area,
			urgency,
			normalizedUnit,
			now,
			sortSpec
		);

		Page<AidNeed> resultPage = aidNeedRepo.findAll(spec, pageable);
		List<MatchingNeedDTO> content = resultPage.getContent().stream()
			.map(this::toMatchingNeedDTO)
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
	public PagedResponse<MatchingOfferDTO> getMatchingOffersForNeed(
			String coordinatorEmail,
			Long needId,
			String search,
			String area,
			boolean sameAreaOnly,
			int page,
			int size) {
		User coordinator = loadCoordinator(coordinatorEmail);
		validatePagination(page, size);

		AidNeed need = aidNeedRepo.findDetailsById(needId)
			.orElseThrow(() -> new ResourceNotFoundException("Community need not found with id: " + needId));
		CoordinatorAreaSupport.requireAreaAccess(coordinator, need.getArea(), "match offers for this community need");

		LocalDateTime now = LocalDateTime.now();
		QuantitySummaryDTO needSummary = validateNeedEligible(need, now);
		BigDecimal needRemaining = needSummary.getRemainingAllocatableQuantity();

		List<ResourceOffer> candidates = resourceOfferRepo.findCompatibleEligibleOffers(
			need.getCategory(),
			need.getUnit(),
			VerificationStatus.VERIFIED,
			ALLOCATABLE_OFFER_STATUSES,
			now
		);

		String normalizedNeedArea = normalizeArea(need.getArea());
		String areaFilter = (area != null && !area.isBlank()) ? area.trim().toLowerCase(Locale.ROOT) : null;
		String searchFilter = (search != null && !search.isBlank()) ? search.trim().toLowerCase(Locale.ROOT) : null;
		Long searchOfferId = parseLongOrNull(search);

		List<MatchingOfferDTO> ranked = new ArrayList<>();
		for (ResourceOffer offer : candidates) {
			QuantitySummaryDTO offerSummary = quantityAccountingService.getOfferQuantitySummary(offer);
			BigDecimal offerRemaining = offerSummary.getRemainingAllocatableQuantity();
			if (offerRemaining.compareTo(BigDecimal.ZERO) <= 0) {
				continue;
			}

			boolean sameArea = normalizedNeedArea.equals(normalizeArea(offer.getArea()));
			if (sameAreaOnly && !sameArea) {
				continue;
			}
			if (areaFilter != null && !normalizeArea(offer.getArea()).contains(areaFilter)) {
				continue;
			}
			if (searchFilter != null && !matchesOfferSearch(offer, searchFilter, searchOfferId)) {
				continue;
			}

			BigDecimal maxAllocatable = needRemaining.min(offerRemaining);
			boolean fullCoverage = offerRemaining.compareTo(needRemaining) >= 0;
			PartnerOrganization partner = offer.getPartner();

			ranked.add(new MatchingOfferDTO(
				offer.getId(),
				partner != null ? partner.getId() : null,
				partner != null ? partner.getName() : null,
				partner != null ? partner.getVerificationStatus() : null,
				offer.getResourceName(),
				offer.getCategory(),
				offer.getQuantity(),
				offer.getUnit(),
				offer.getArea(),
				sameArea,
				offer.getDescription(),
				offer.getAvailableFrom(),
				offer.getAvailableUntil(),
				offer.getStatus(),
				offerSummary.getActiveReservedQuantity(),
				offerSummary.getVerifiedDeliveredQuantity(),
				offerRemaining,
				maxAllocatable,
				fullCoverage,
				offer.getCreatedAt()
			));
		}

		ranked.sort(
			Comparator.comparing(MatchingOfferDTO::isSameArea).reversed()
				.thenComparing(Comparator.comparing(MatchingOfferDTO::isFullNeedCoverage).reversed())
				.thenComparing(MatchingOfferDTO::getAvailableUntil)
				.thenComparing(Comparator.comparing(MatchingOfferDTO::getMaxAllocatableQuantity).reversed())
				.thenComparing(MatchingOfferDTO::getId)
		);

		long totalElements = ranked.size();
		int totalPages = totalElements == 0 ? 0 : (int) Math.ceil((double) totalElements / size);
		int fromIndex = page * size;
		List<MatchingOfferDTO> pageContent = fromIndex >= ranked.size()
			? List.of()
			: ranked.subList(fromIndex, Math.min(fromIndex + size, ranked.size()));

		boolean isFirst = page == 0;
		boolean isLast = totalPages == 0 || page >= totalPages - 1;
		return new PagedResponse<>(pageContent, page, size, totalElements, totalPages, isFirst, isLast);
	}

	private QuantitySummaryDTO validateNeedEligible(AidNeed need, LocalDateTime now) {
		if (need.getStatus() != NeedStatus.OPEN && need.getStatus() != NeedStatus.PARTIALLY_FULFILLED) {
			throw new ConflictException(
				"Community need #" + need.getId() + " is not eligible for matching. Current status: "
				+ need.getStatus().name() + "."
			);
		}
		if (need.getValidUntil() == null || !need.getValidUntil().isAfter(now)) {
			throw new ConflictException(
				"Community need #" + need.getId() + " has passed its validity deadline and cannot be matched."
			);
		}
		QuantitySummaryDTO summary = quantityAccountingService.getNeedQuantitySummary(need);
		if (summary.getRemainingAllocatableQuantity().compareTo(BigDecimal.ZERO) <= 0) {
			throw new ConflictException(
				"Community need #" + need.getId() + " is already fully reserved and has no remaining allocatable quantity."
			);
		}
		return summary;
	}

	private MatchingNeedDTO toMatchingNeedDTO(AidNeed need) {
		QuantitySummaryDTO summary = quantityAccountingService.getNeedQuantitySummary(need);
		return new MatchingNeedDTO(
			need.getId(),
			need.getCategory(),
			need.getQuantity(),
			need.getUnit(),
			need.getUrgency(),
			need.getArea(),
			need.getHouseholdSizeBand(),
			need.getDescription(),
			need.getValidUntil(),
			need.getStatus(),
			summary.getActiveReservedQuantity(),
			summary.getVerifiedDeliveredQuantity(),
			summary.getRemainingAllocatableQuantity(),
			summary.getRemainingUnfulfilledQuantity(),
			summary.getAllocationIndicator(),
			need.getCreatedAt(),
			need.getUpdatedAt()
		);
	}

	private User loadCoordinator(String email) {
		String normalized = NeedValidationSupport.normalizeEmail(email);
		User user = userRepo.findByEmail(normalized)
			.orElseThrow(() -> new ResourceNotFoundException("Authenticated coordinator user not found."));
		if (user.getRole() != Role.COORDINATOR) {
			throw new AccessDeniedException("Only field coordinators can access resource matching.");
		}
		return user;
	}

	private Specification<AidNeed> buildEligibleNeedsSpecification(
			List<String> assignedAreaKeys,
			String search,
			String category,
			String area,
			UrgencyLevel urgency,
			String unit,
			LocalDateTime now,
			SortSpec sortSpec) {
		return (root, query, cb) -> {
			List<Predicate> predicates = new ArrayList<>();

			predicates.add(cb.lower(cb.trim(root.get("area"))).in(assignedAreaKeys));
			predicates.add(root.get("status").in(List.of(NeedStatus.OPEN, NeedStatus.PARTIALLY_FULFILLED)));
			predicates.add(cb.greaterThan(root.get("validUntil"), now));

			Subquery<BigDecimal> allocatedSumSubquery = query.subquery(BigDecimal.class);
			Root<Allocation> allocRoot = allocatedSumSubquery.from(Allocation.class);
			allocatedSumSubquery.select(cb.coalesce(cb.sum(allocRoot.get("allocatedQty")), BigDecimal.ZERO));
			allocatedSumSubquery.where(
				cb.equal(allocRoot.get("need"), root),
				cb.notEqual(allocRoot.get("status"), AllocationStatus.CANCELLED)
			);
			predicates.add(cb.greaterThan(root.get("quantity"), allocatedSumSubquery));

			if (search != null && !search.isBlank()) {
				String trimmed = search.trim();
				String pattern = "%" + trimmed.toLowerCase(Locale.ROOT) + "%";
				List<Predicate> searchOr = new ArrayList<>();
				searchOr.add(cb.like(cb.lower(root.get("area")), pattern));
				searchOr.add(cb.like(cb.lower(root.get("description")), pattern));
				searchOr.add(cb.like(cb.lower(root.get("category")), pattern));
				Long searchId = parseLongOrNull(trimmed);
				if (searchId != null) {
					searchOr.add(cb.equal(root.get("id"), searchId));
				}
				predicates.add(cb.or(searchOr.toArray(new Predicate[0])));
			}

			if (category != null) {
				predicates.add(cb.equal(root.get("category"), category));
			}
			if (unit != null) {
				predicates.add(cb.equal(root.get("unit"), unit));
			}
			if (urgency != null) {
				predicates.add(cb.equal(root.get("urgency"), urgency));
			}
			if (area != null && !area.isBlank()) {
				predicates.add(cb.like(cb.lower(root.get("area")), "%" + area.trim().toLowerCase(Locale.ROOT) + "%"));
			}

			if (sortSpec.prioritySort()
					&& query.getResultType() != Long.class
					&& query.getResultType() != long.class) {
				Expression<Integer> urgencyPriority = cb.<UrgencyLevel, Integer>selectCase(root.<UrgencyLevel>get("urgency"))
					.when(UrgencyLevel.CRITICAL, 1)
					.when(UrgencyLevel.HIGH, 2)
					.when(UrgencyLevel.MEDIUM, 3)
					.when(UrgencyLevel.LOW, 4)
					.otherwise(5);
				query.orderBy(
					cb.asc(urgencyPriority),
					cb.asc(root.get("validUntil")),
					cb.asc(root.get("createdAt")),
					cb.asc(root.get("id"))
				);
			}

			return cb.and(predicates.toArray(new Predicate[0]));
		};
	}

	private boolean matchesOfferSearch(ResourceOffer offer, String patternLower, Long searchOfferId) {
		if (searchOfferId != null && offer.getId().equals(searchOfferId)) {
			return true;
		}
		if (offer.getResourceName() != null && offer.getResourceName().toLowerCase(Locale.ROOT).contains(patternLower)) {
			return true;
		}
		if (offer.getArea() != null && offer.getArea().toLowerCase(Locale.ROOT).contains(patternLower)) {
			return true;
		}
		PartnerOrganization partner = offer.getPartner();
		return partner != null && partner.getName() != null
			&& partner.getName().toLowerCase(Locale.ROOT).contains(patternLower);
	}

	private String normalizeArea(String area) {
		return area != null ? area.trim().toLowerCase(Locale.ROOT) : "";
	}

	private Long parseLongOrNull(String value) {
		if (value == null || value.isBlank()) {
			return null;
		}
		try {
			return Long.parseLong(value.trim());
		} catch (NumberFormatException ex) {
			return null;
		}
	}

	private void validatePagination(int page, int size) {
		if (page < 0) {
			throw new BadRequestException("Page index must be 0 or greater.");
		}
		if (size < 1 || size > MAX_PAGE_SIZE) {
			throw new BadRequestException("Page size must be between 1 and " + MAX_PAGE_SIZE + ".");
		}
	}

	private SortSpec parseNeedSort(String rawSort) {
		if (rawSort == null || rawSort.isBlank()) {
			return new SortSpec("priority", Sort.Direction.ASC, true);
		}
		String[] parts = rawSort.split(",");
		String field = parts[0].trim();
		if (!ALLOWED_SORT_FIELDS.contains(field)) {
			throw new BadRequestException(
				"Invalid sort field '" + field + "'. Allowed fields: priority, urgency, validUntil, createdAt, quantity."
			);
		}
		if ("priority".equals(field) || "urgency".equals(field)) {
			return new SortSpec(field, Sort.Direction.ASC, true);
		}
		Sort.Direction direction = Sort.Direction.ASC;
		if (parts.length > 1 && !parts[1].isBlank()) {
			String dir = parts[1].trim().toUpperCase(Locale.ROOT);
			if ("DESC".equals(dir)) {
				direction = Sort.Direction.DESC;
			} else if (!"ASC".equals(dir)) {
				throw new BadRequestException("Invalid sort direction '" + parts[1] + "'. Allowed values: asc, desc.");
			}
		}
		return new SortSpec(field, direction, false);
	}

	private record SortSpec(String field, Sort.Direction direction, boolean prioritySort) {
	}
}
