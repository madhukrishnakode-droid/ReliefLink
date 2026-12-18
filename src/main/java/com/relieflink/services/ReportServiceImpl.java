package com.relieflink.services;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.relieflink.dto.AllocationReportDTO;
import com.relieflink.dto.AreaReportDTO;
import com.relieflink.dto.CategoryReportDTO;
import com.relieflink.dto.ContributionDTO;
import com.relieflink.dto.DeliveryPerformanceDTO;
import com.relieflink.dto.FulfilmentReportDTO;
import com.relieflink.dto.ImpactReportDTO;
import com.relieflink.dto.NeedReportDTO;
import com.relieflink.dto.PagedReportResponseDTO;
import com.relieflink.dto.PartnerContributionReportDTO;
import com.relieflink.dto.ReportFilterDTO;
import com.relieflink.dto.ReportOverviewDTO;
import com.relieflink.dto.ResourceUtilizationDTO;
import com.relieflink.dto.StatusCountDTO;
import com.relieflink.dto.TrendReportDTO;
import com.relieflink.dto.UnitQuantitySummaryDTO;
import com.relieflink.dto.VolunteerActivityReportDTO;
import com.relieflink.exceptions.BadRequestException;
import com.relieflink.exceptions.ResourceNotFoundException;
import com.relieflink.models.AidNeed;
import com.relieflink.models.Allocation;
import com.relieflink.models.AllocationStatus;
import com.relieflink.models.DeliveryProof;
import com.relieflink.models.DeliveryVerificationStatus;
import com.relieflink.models.DispatchStatus;
import com.relieflink.models.DispatchTask;
import com.relieflink.models.NeedStatus;
import com.relieflink.models.OfferStatus;
import com.relieflink.models.PartnerOrganization;
import com.relieflink.models.ResourceCategory;
import com.relieflink.models.ResourceOffer;
import com.relieflink.models.Role;
import com.relieflink.models.UrgencyLevel;
import com.relieflink.models.User;
import com.relieflink.models.VerificationMethod;
import com.relieflink.models.VerificationStatus;
import com.relieflink.repos.AidNeedRepo;
import com.relieflink.repos.AllocationRepo;
import com.relieflink.repos.AuditEventRepo;
import com.relieflink.repos.DispatchTaskRepo;
import com.relieflink.repos.PartnerRepo;
import com.relieflink.repos.ResourceOfferRepo;
import com.relieflink.repos.UserRepo;

@Service
public class ReportServiceImpl implements ReportService {

	private static final BigDecimal HUNDRED = new BigDecimal("100");
	private static final BigDecimal MINUTES_PER_HOUR = new BigDecimal("60");
	private static final DateTimeFormatter SHORT_DATE_FMT = DateTimeFormatter.ofPattern("MMM d");
	private static final DateTimeFormatter MONTH_FMT = DateTimeFormatter.ofPattern("MMM yyyy");

	private static final List<NeedStatus> ACTIVE_OPEN_NEED_STATUSES = List.of(
		NeedStatus.OPEN,
		NeedStatus.PARTIALLY_FULFILLED,
		NeedStatus.PARTIALLY_ALLOCATED,
		NeedStatus.ALLOCATED
	);
	private static final Set<NeedStatus> EXCLUDED_FULFILMENT_STATUSES = Set.of(
		NeedStatus.PENDING,
		NeedStatus.REJECTED,
		NeedStatus.CANCELLED
	);
	private static final Set<String> NEED_SORTS = Set.of(
		"createdAt", "validUntil", "quantity", "verifiedFulfilmentPercentage", "urgency", "id"
	);
	private static final Set<String> AREA_SORTS = Set.of(
		"lowestFulfilment", "unmetNeeds", "urgentNeeds", "area"
	);
	private static final Set<String> RESOURCE_SORTS = Set.of(
		"createdAt", "availableUntil", "offeredQuantity", "verifiedUtilizationPercentage", "reservationUtilizationPercentage", "id"
	);
	private static final Set<String> ALLOCATION_SORTS = Set.of(
		"createdAt", "allocatedQuantity", "status", "id"
	);
	private static final Set<String> DELIVERY_SORTS = Set.of(
		"deliveredAt", "plannedDeliveryAt", "verificationTimestamp", "deliveryDelayHours", "verificationDelayHours", "id"
	);
	private static final Set<String> FULFILMENT_SORTS = Set.of(
		"createdAt", "verifiedFulfilmentPercentage", "remainingUnfulfilledQuantity", "verificationDate", "id"
	);
	private static final Set<String> PARTNER_SORTS = Set.of(
		"verifiedDeliveryCount", "publishedOfferCount", "organizationName", "id"
	);
	private static final Set<String> VOLUNTEER_SORTS = Set.of(
		"verifiedDeliveryCount", "physicallyDeliveredTaskCount", "currentlyOverdueTaskCount", "volunteerName", "id"
	);
	private static final Set<String> CONTRIBUTION_SORTS = Set.of(
		"confirmedAt", "deliveredAt", "verifiedDeliveredQty", "area", "id"
	);

	@Autowired
	private UserRepo userRepo;

	@Autowired
	private PartnerRepo partnerRepo;

	@Autowired
	private AidNeedRepo aidNeedRepo;

	@Autowired
	private ResourceOfferRepo resourceOfferRepo;

	@Autowired
	private AllocationRepo allocationRepo;

	@Autowired
	private DispatchTaskRepo dispatchTaskRepo;

	@Autowired
	private AuditEventRepo auditEventRepo;

	@Override
	@Transactional(readOnly = true)
	public ReportOverviewDTO getOverview(String coordinatorEmail, ReportFilterDTO rawFilter) {
		ReportFilterDTO filter = ReportValidationSupport.normalizeAndPopulateBounds(
			rawFilter,
			"Cohorts filtered by record creation date; deliveries by actual delivery/verification timestamps"
		);
		authorizeReportActor(coordinatorEmail, filter);
		validateReferencedActors(filter);
		LocalDateTime now = LocalDateTime.now();

		List<AidNeed> needs = aidNeedRepo.findAllOrderByCreatedAtDesc().stream()
			.filter(n -> ReportValidationSupport.withinRange(n.getCreatedAt(), filter))
			.filter(n -> matchesTextAndCategory(n.getCategory(), n.getUnit(), n.getArea(), filter))
			.toList();
		Map<Long, BigDecimal> verifiedByNeed = toIdBigDecimalMap(allocationRepo.sumVerifiedDeliveredGroupedByNeedId());

		NeedCohortStats needStats = computeNeedCohortStats(needs, verifiedByNeed, now);

		List<ResourceOffer> offers = resourceOfferRepo.findAllWithPartnerForReports().stream()
			.filter(o -> ReportValidationSupport.withinRange(o.getCreatedAt(), filter))
			.filter(o -> matchesOfferFilter(o, filter))
			.toList();
		Map<Long, BigDecimal> reservedByOffer = toIdBigDecimalMap(allocationRepo.sumActiveReservedGroupedByAllOffers());
		Map<Long, BigDecimal> verifiedByOffer = toIdBigDecimalMap(allocationRepo.sumVerifiedDeliveredGroupedByAllOffers());

		long currentlyAvailableOffers = 0;
		Set<Long> participatingPartnerIds = new HashSet<>();
		for (ResourceOffer o : offers) {
			if (o.getPartner() != null && o.getPartner().getVerificationStatus() == VerificationStatus.VERIFIED) {
				participatingPartnerIds.add(o.getPartner().getId());
			}
			BigDecimal rem = computeRemaining(o.getQuantity(), reservedByOffer.get(o.getId()), verifiedByOffer.get(o.getId()));
			if (isCurrentlyAllocatable(o, rem, now)) {
				currentlyAvailableOffers++;
			}
		}

		List<Allocation> allocations = allocationRepo.findAllWithDetailsForReports().stream()
			.filter(a -> ReportValidationSupport.withinRange(a.getCreatedAt(), filter))
			.filter(a -> matchesAllocationFilter(a, filter))
			.toList();
		long activeAllocations = allocations.stream()
			.filter(a -> a.getStatus() != AllocationStatus.CANCELLED && a.getStatus() != AllocationStatus.FULFILLED)
			.count();

		List<DispatchTask> dispatches = dispatchTaskRepo.findAllWithDetailsForReports().stream()
			.filter(d -> matchesDispatchScopeFilter(d, filter))
			.toList();

		long reportedDeliveries = 0;
		long verifiedDeliveries = 0;
		long pendingVerification = 0;
		long onTimeCount = 0;
		long evaluatedDeadlineCount = 0;
		Set<Long> participatingVolunteers = new HashSet<>();

		for (DispatchTask d : dispatches) {
			if (d.getVolunteer() != null && ReportValidationSupport.withinRange(
					coalesceTs(d.getAssignedAt(), d.getCreatedAt()), filter)) {
				participatingVolunteers.add(d.getVolunteer().getId());
			}
			if (d.getStatus() != DispatchStatus.CANCELLED
					&& d.getDeliveredAt() != null
					&& ReportValidationSupport.withinRange(d.getDeliveredAt(), filter)) {
				reportedDeliveries++;
				LocalDateTime deadline = DispatchSupport.effectiveDeliveryDeadline(d);
				if (deadline != null) {
					evaluatedDeadlineCount++;
					if (!d.getDeliveredAt().isAfter(deadline)) {
						onTimeCount++;
					}
				}
			}
			DeliveryProof dp = d.getDeliveryProof();
			boolean isVerified = d.getStatus() == DispatchStatus.CONFIRMED
				|| (dp != null && dp.getVerificationStatus() == DeliveryVerificationStatus.VERIFIED);
			if (isVerified && ReportValidationSupport.withinRange(dp != null ? dp.getConfirmedAt() : d.getDeliveredAt(), filter)) {
				verifiedDeliveries++;
			} else if (d.getStatus() == DispatchStatus.DELIVERED && ReportValidationSupport.withinRange(d.getDeliveredAt(), filter)) {
				pendingVerification++;
			}
		}

		BigDecimal onTimeRate = evaluatedDeadlineCount == 0
			? null
			: BigDecimal.valueOf(onTimeCount)
				.multiply(HUNDRED)
				.divide(BigDecimal.valueOf(evaluatedDeadlineCount), 2, RoundingMode.HALF_UP);

		ReportOverviewDTO dto = new ReportOverviewDTO();
		dto.setTotalRegisteredNeeds(needStats.totalCount);
		dto.setEligibleVerifiedNeeds(needStats.eligibleCount);
		dto.setActiveOpenNeeds(needStats.activeOpenCount);
		dto.setPartiallyFulfilledNeeds(needStats.partiallyFulfilledCount);
		dto.setFullyFulfilledNeeds(needStats.fullyFulfilledCount);
		dto.setExpiredNeeds(needStats.expiredCount);
		dto.setAverageVerifiedNeedFulfilmentPercentage(needStats.averageFulfilmentPct);
		dto.setFullyFulfilledNeedRate(needStats.fullyFulfilledRate);
		dto.setResourceOfferCount(offers.size());
		dto.setCurrentlyAvailableOfferCount(currentlyAvailableOffers);
		dto.setAllocationCount(allocations.size());
		dto.setActiveAllocationCount(activeAllocations);
		dto.setReportedDeliveryCount(reportedDeliveries);
		dto.setVerifiedDeliveryCount(verifiedDeliveries);
		dto.setPendingDeliveryVerificationCount(pendingVerification);
		dto.setOnTimeDeliveryCount(onTimeCount);
		dto.setEvaluatedDeadlineDeliveryCount(evaluatedDeadlineCount);
		dto.setOnTimeDeliveryRate(onTimeRate);
		dto.setParticipatingPartnerCount(participatingPartnerIds.size());
		dto.setParticipatingVolunteerCount(participatingVolunteers.size());
		dto.setDateBasisSummary(
			"Needs/Offers/Allocations by creation date; Reported deliveries by deliveredAt; Verified deliveries by DeliveryProof.confirmedAt; On-time rate evaluated only on non-cancelled delivered tasks with planned delivery deadline."
		);
		dto.setAppliedFilters(filter);
		dto.setGeneratedAt(now);
		return dto;
	}

	@Override
	@Transactional(readOnly = true)
	public PagedReportResponseDTO<NeedReportDTO> getNeedsReport(
			String coordinatorEmail,
			ReportFilterDTO rawFilter,
			int page,
			int size,
			String sort) {
		ReportValidationSupport.validatePagination(page, size);
		ReportFilterDTO filter = ReportValidationSupport.normalizeAndPopulateBounds(
			rawFilter,
			"Community need creation date (createdAt)"
		);
		authorizeReportActor(coordinatorEmail, filter);
		NeedStatus statusFilter = ReportValidationSupport.parseNeedStatus(filter.getStatus());
		UrgencyLevel urgencyFilter = filter.getUrgency() != null ? UrgencyLevel.valueOf(filter.getUrgency()) : null;
		ReportValidationSupport.SortSpec sortSpec = ReportValidationSupport.parseSort(
			sort, "createdAt", Sort.Direction.DESC, NEED_SORTS
		);
		LocalDateTime now = LocalDateTime.now();

		List<AidNeed> needs = aidNeedRepo.findAllOrderByCreatedAtDesc().stream()
			.filter(n -> ReportValidationSupport.withinRange(n.getCreatedAt(), filter))
			.filter(n -> matchesTextAndCategory(n.getCategory(), n.getUnit(), n.getArea(), filter))
			.filter(n -> urgencyFilter == null || n.getUrgency() == urgencyFilter)
			.filter(n -> statusFilter == null || n.getStatus() == statusFilter)
			.toList();

		Map<Long, BigDecimal> reservedByNeed = toIdBigDecimalMap(allocationRepo.sumActiveReservedGroupedByNeedId());
		Map<Long, BigDecimal> verifiedByNeed = toIdBigDecimalMap(allocationRepo.sumVerifiedDeliveredGroupedByNeedId());

		NeedCohortStats stats = computeNeedCohortStats(needs, verifiedByNeed, now);
		Map<String, UnitQuantityAccumulator> unitAcc = new LinkedHashMap<>();
		List<NeedReportDTO> rows = new ArrayList<>(needs.size());

		for (AidNeed n : needs) {
			BigDecimal req = safeQty(n.getQuantity());
			BigDecimal res = safeQty(reservedByNeed.get(n.getId()));
			BigDecimal ver = safeQty(verifiedByNeed.get(n.getId()));
			BigDecimal remUnfulfilled = req.subtract(ver);
			BigDecimal remAllocatable = req.subtract(res).subtract(ver);
			BigDecimal pct = computeRatioPct(ver, req);

			rows.add(new NeedReportDTO(
				n.getId(),
				n.getCategory(),
				req,
				n.getUnit(),
				n.getUrgency(),
				n.getArea(),
				n.getHouseholdSizeBand(),
				n.getCreatedAt(),
				n.getVerifiedAt(),
				n.getValidUntil(),
				n.getStatus(),
				res,
				ver,
				remUnfulfilled,
				remAllocatable,
				pct
			));

			UnitQuantityAccumulator acc = unitAcc.computeIfAbsent(
				unitKey(n.getCategory(), n.getUnit()),
				k -> new UnitQuantityAccumulator(n.getCategory(), n.getUnit())
			);
			acc.addNeed(req, res, ver, remUnfulfilled);
		}

		Comparator<NeedReportDTO> comp = switch (sortSpec.field()) {
			case "validUntil" -> Comparator.comparing(NeedReportDTO::getValidUntil, Comparator.nullsLast(Comparator.naturalOrder()));
			case "quantity" -> Comparator.comparing(NeedReportDTO::getRequiredQuantity);
			case "verifiedFulfilmentPercentage" -> Comparator.comparing(NeedReportDTO::getVerifiedFulfilmentPercentage);
			case "urgency" -> Comparator.comparingInt(r -> urgencyWeight(r.getUrgency()));
			case "id" -> Comparator.comparing(NeedReportDTO::getNeedId);
			default -> Comparator.comparing(NeedReportDTO::getCreatedAt, Comparator.nullsLast(Comparator.naturalOrder()));
		};
		rows.sort(ReportValidationSupport.maybeReverse(comp, sortSpec.direction()).thenComparing(NeedReportDTO::getNeedId));

		Map<String, Object> summary = new LinkedHashMap<>();
		summary.put("totalNeeds", stats.totalCount);
		summary.put("pendingNeeds", stats.pendingCount);
		summary.put("activeOpenNeeds", stats.activeOpenCount);
		summary.put("partiallyFulfilledNeeds", stats.partiallyFulfilledCount);
		summary.put("fullyFulfilledNeeds", stats.fullyFulfilledCount);
		summary.put("expiredNeeds", stats.expiredCount);
		summary.put("rejectedNeeds", stats.rejectedCount);
		summary.put("cancelledNeeds", stats.cancelledCount);
		summary.put("eligibleVerifiedNeeds", stats.eligibleCount);
		summary.put("averageVerifiedFulfilmentPercentage", stats.averageFulfilmentPct);
		summary.put("fullyFulfilledNeedRate", stats.fullyFulfilledRate);

		Map<NeedStatus, Long> statusDist = new EnumMap<>(NeedStatus.class);
		for (AidNeed n : needs) {
			statusDist.merge(n.getStatus(), 1L, Long::sum);
		}
		List<StatusCountDTO> distributions = statusDist.entrySet().stream()
			.map(e -> new StatusCountDTO(e.getKey().name(), e.getKey().name(), e.getValue()))
			.toList();

		return paginate(rows, page, size, summary, distributions, toUnitSummaries(unitAcc), filter, now);
	}

	@Override
	@Transactional(readOnly = true)
	public PagedReportResponseDTO<CategoryReportDTO> getCategoryReport(
			String coordinatorEmail,
			ReportFilterDTO rawFilter) {
		ReportFilterDTO filter = ReportValidationSupport.normalizeAndPopulateBounds(
			rawFilter,
			"Community needs by creation date (createdAt); deliveries counted for verified dispatches of matching needs"
		);
		authorizeReportActor(coordinatorEmail, filter);
		LocalDateTime now = LocalDateTime.now();

		List<AidNeed> needs = aidNeedRepo.findAllOrderByCreatedAtDesc().stream()
			.filter(n -> ReportValidationSupport.withinRange(n.getCreatedAt(), filter))
			.filter(n -> matchesTextAndCategory(n.getCategory(), n.getUnit(), n.getArea(), filter))
			.toList();

		Map<Long, BigDecimal> reservedByNeed = toIdBigDecimalMap(allocationRepo.sumActiveReservedGroupedByNeedId());
		Map<Long, BigDecimal> verifiedByNeed = toIdBigDecimalMap(allocationRepo.sumVerifiedDeliveredGroupedByNeedId());

		// Verified deliveries grouped by category (without duplicating joins)
		Map<String, Long> verifiedDeliveriesByCategory = new HashMap<>();
		for (DispatchTask d : dispatchTaskRepo.findAllWithDetailsForReports()) {
			DeliveryProof dp = d.getDeliveryProof();
			boolean isVerified = d.getStatus() == DispatchStatus.CONFIRMED
				|| (dp != null && dp.getVerificationStatus() == DeliveryVerificationStatus.VERIFIED);
			if (!isVerified) {
				continue;
			}
			AidNeed need = d.getAllocation().getNeed();
			if (!ReportValidationSupport.withinRange(need.getCreatedAt(), filter)) {
				continue;
			}
			if (!matchesTextAndCategory(need.getCategory(), need.getUnit(), need.getArea(), filter)) {
				continue;
			}
			verifiedDeliveriesByCategory.merge(need.getCategory().toUpperCase(Locale.ROOT), 1L, Long::sum);
		}

		List<String> targetCategories = filter.getCategory() != null
			? List.of(filter.getCategory())
			: java.util.Arrays.stream(ResourceCategory.values()).map(Enum::name).toList();

		List<CategoryReportDTO> rows = new ArrayList<>();
		long overallTotalNeeds = 0;
		long overallEligibleNeeds = 0;
		long overallFulfilledNeeds = 0;
		long overallVerifiedDeliveries = 0;

		for (String cat : targetCategories) {
			List<AidNeed> catNeeds = needs.stream()
				.filter(n -> cat.equalsIgnoreCase(n.getCategory()))
				.toList();
			NeedCohortStats stats = computeNeedCohortStats(catNeeds, verifiedByNeed, now);

			Map<String, UnitQuantityAccumulator> catUnits = new LinkedHashMap<>();
			for (AidNeed n : catNeeds) {
				BigDecimal req = safeQty(n.getQuantity());
				BigDecimal res = safeQty(reservedByNeed.get(n.getId()));
				BigDecimal ver = safeQty(verifiedByNeed.get(n.getId()));
				UnitQuantityAccumulator acc = catUnits.computeIfAbsent(
					unitKey(cat, n.getUnit()),
					k -> new UnitQuantityAccumulator(cat, n.getUnit())
				);
				acc.addNeed(req, res, ver, req.subtract(ver));
			}

			long catVerifiedDeliveries = verifiedDeliveriesByCategory.getOrDefault(cat, 0L);
			rows.add(new CategoryReportDTO(
				cat,
				stats.totalCount,
				stats.eligibleCount,
				stats.activeOpenCount,
				stats.partiallyFulfilledCount,
				stats.fullyFulfilledCount,
				stats.expiredCount,
				stats.averageFulfilmentPct,
				stats.fullyFulfilledRate,
				catVerifiedDeliveries,
				toUnitSummaries(catUnits)
			));

			overallTotalNeeds += stats.totalCount;
			overallEligibleNeeds += stats.eligibleCount;
			overallFulfilledNeeds += stats.fullyFulfilledCount;
			overallVerifiedDeliveries += catVerifiedDeliveries;
		}

		NeedCohortStats allStats = computeNeedCohortStats(needs, verifiedByNeed, now);
		Map<String, Object> summary = new LinkedHashMap<>();
		summary.put("categoryCount", rows.size());
		summary.put("totalRegisteredNeeds", overallTotalNeeds);
		summary.put("eligibleVerifiedNeeds", overallEligibleNeeds);
		summary.put("fullyFulfilledNeeds", overallFulfilledNeeds);
		summary.put("verifiedDeliveryCount", overallVerifiedDeliveries);
		summary.put("averageVerifiedFulfilmentPercentage", allStats.averageFulfilmentPct);
		summary.put("fullyFulfilledNeedRate", allStats.fullyFulfilledRate);

		List<StatusCountDTO> dist = rows.stream()
			.filter(r -> r.getTotalRegisteredNeeds() > 0)
			.map(r -> new StatusCountDTO(r.getCategory(), r.getCategory(), r.getTotalRegisteredNeeds()))
			.toList();

		return paginate(rows, 0, Math.max(1, rows.size()), summary, dist, List.of(), filter, now);
	}

	@Override
	@Transactional(readOnly = true)
	public PagedReportResponseDTO<AreaReportDTO> getAreaReport(
			String coordinatorEmail,
			ReportFilterDTO rawFilter,
			String sort) {
		ReportFilterDTO filter = ReportValidationSupport.normalizeAndPopulateBounds(
			rawFilter,
			"Community needs by creation date (createdAt), grouped by approximate service area"
		);
		authorizeReportActor(coordinatorEmail, filter);
		ReportValidationSupport.SortSpec sortSpec = ReportValidationSupport.parseSort(
			sort, "unmetNeeds", Sort.Direction.DESC, AREA_SORTS
		);
		LocalDateTime now = LocalDateTime.now();

		List<AidNeed> needs = aidNeedRepo.findAllOrderByCreatedAtDesc().stream()
			.filter(n -> ReportValidationSupport.withinRange(n.getCreatedAt(), filter))
			.filter(n -> matchesTextAndCategory(n.getCategory(), n.getUnit(), n.getArea(), filter))
			.toList();
		Map<Long, BigDecimal> verifiedByNeed = toIdBigDecimalMap(allocationRepo.sumVerifiedDeliveredGroupedByNeedId());

		Map<String, Long> verifiedDeliveriesByArea = new HashMap<>();
		for (DispatchTask d : dispatchTaskRepo.findAllWithDetailsForReports()) {
			DeliveryProof dp = d.getDeliveryProof();
			boolean isVerified = d.getStatus() == DispatchStatus.CONFIRMED
				|| (dp != null && dp.getVerificationStatus() == DeliveryVerificationStatus.VERIFIED);
			if (!isVerified) {
				continue;
			}
			AidNeed need = d.getAllocation().getNeed();
			if (!ReportValidationSupport.withinRange(need.getCreatedAt(), filter)
					|| !matchesTextAndCategory(need.getCategory(), need.getUnit(), need.getArea(), filter)) {
				continue;
			}
			verifiedDeliveriesByArea.merge(normalizeKey(need.getArea()), 1L, Long::sum);
		}

		Map<String, List<AidNeed>> needsByArea = new LinkedHashMap<>();
		Map<String, String> areaDisplayNames = new HashMap<>();
		for (AidNeed n : needs) {
			String key = normalizeKey(n.getArea());
			areaDisplayNames.putIfAbsent(key, n.getArea() != null ? n.getArea().trim() : "Unspecified");
			needsByArea.computeIfAbsent(key, k -> new ArrayList<>()).add(n);
		}

		List<AreaReportDTO> rows = new ArrayList<>();
		for (Map.Entry<String, List<AidNeed>> entry : needsByArea.entrySet()) {
			String key = entry.getKey();
			List<AidNeed> areaNeeds = entry.getValue();
			NeedCohortStats stats = computeNeedCohortStats(areaNeeds, verifiedByNeed, now);
			long urgentActive = areaNeeds.stream()
				.filter(n -> ACTIVE_OPEN_NEED_STATUSES.contains(n.getStatus()))
				.filter(n -> n.getValidUntil() == null || n.getValidUntil().isAfter(now))
				.filter(n -> n.getUrgency() == UrgencyLevel.CRITICAL || n.getUrgency() == UrgencyLevel.HIGH)
				.count();
			long unmet = stats.eligibleCount - stats.fullyFulfilledCount;

			rows.add(new AreaReportDTO(
				areaDisplayNames.get(key),
				stats.totalCount,
				stats.eligibleCount,
				stats.activeOpenCount,
				urgentActive,
				stats.partiallyFulfilledCount,
				stats.fullyFulfilledCount,
				unmet,
				stats.averageFulfilmentPct,
				stats.fullyFulfilledRate,
				verifiedDeliveriesByArea.getOrDefault(key, 0L)
			));
		}

		Comparator<AreaReportDTO> comp = switch (sortSpec.field()) {
			case "lowestFulfilment" -> Comparator.comparing(
				AreaReportDTO::getAverageVerifiedFulfilmentPercentage,
				Comparator.nullsLast(Comparator.naturalOrder())
			);
			case "urgentNeeds" -> Comparator.comparingLong(AreaReportDTO::getUrgentActiveNeeds);
			case "area" -> Comparator.comparing(AreaReportDTO::getArea, String.CASE_INSENSITIVE_ORDER);
			default -> Comparator.comparingLong(AreaReportDTO::getRemainingUnmetNeeds);
		};
		// Notice default directions: lowestFulfilment natural ascending unless user specifies desc; unmetNeeds/urgentNeeds follow requested direction!
		if ("lowestFulfilment".equals(sortSpec.field()) && sort == null) {
			rows.sort(comp.thenComparing(AreaReportDTO::getArea, String.CASE_INSENSITIVE_ORDER));
		} else {
			rows.sort(ReportValidationSupport.maybeReverse(comp, sortSpec.direction())
				.thenComparing(AreaReportDTO::getArea, String.CASE_INSENSITIVE_ORDER));
		}

		NeedCohortStats allStats = computeNeedCohortStats(needs, verifiedByNeed, now);
		Map<String, Object> summary = new LinkedHashMap<>();
		summary.put("areaCount", rows.size());
		summary.put("totalRegisteredNeeds", allStats.totalCount);
		summary.put("eligibleVerifiedNeeds", allStats.eligibleCount);
		summary.put("remainingUnmetNeeds", allStats.eligibleCount - allStats.fullyFulfilledCount);
		summary.put("averageVerifiedFulfilmentPercentage", allStats.averageFulfilmentPct);

		return paginate(rows, 0, Math.max(1, rows.size()), summary, List.of(), List.of(), filter, now);
	}

	@Override
	@Transactional(readOnly = true)
	public PagedReportResponseDTO<ResourceUtilizationDTO> getResourceUtilizationReport(
			String coordinatorEmail,
			ReportFilterDTO rawFilter,
			int page,
			int size,
			String sort) {
		ReportValidationSupport.validatePagination(page, size);
		ReportFilterDTO filter = ReportValidationSupport.normalizeAndPopulateBounds(
			rawFilter,
			"Resource offer creation date (createdAt)"
		);
		authorizeReportActor(coordinatorEmail, filter);
		validateReferencedActors(filter);
		ReportValidationSupport.SortSpec sortSpec = ReportValidationSupport.parseSort(
			sort, "createdAt", Sort.Direction.DESC, RESOURCE_SORTS
		);
		return buildResourceUtilizationReport(null, filter, page, size, sortSpec);
	}

	@Override
	@Transactional(readOnly = true)
	public PagedReportResponseDTO<AllocationReportDTO> getAllocationReport(
			String coordinatorEmail,
			ReportFilterDTO rawFilter,
			int page,
			int size,
			String sort) {
		ReportValidationSupport.validatePagination(page, size);
		ReportFilterDTO filter = ReportValidationSupport.normalizeAndPopulateBounds(
			rawFilter,
			"Allocation creation date (createdAt)"
		);
		authorizeReportActor(coordinatorEmail, filter);
		validateReferencedActors(filter);
		AllocationStatus statusFilter = ReportValidationSupport.parseAllocationStatus(filter.getStatus());
		ReportValidationSupport.SortSpec sortSpec = ReportValidationSupport.parseSort(
			sort, "createdAt", Sort.Direction.DESC, ALLOCATION_SORTS
		);
		LocalDateTime now = LocalDateTime.now();

		List<Allocation> allocations = allocationRepo.findAllWithDetailsForReports().stream()
			.filter(a -> ReportValidationSupport.withinRange(a.getCreatedAt(), filter))
			.filter(a -> matchesAllocationFilter(a, filter))
			.filter(a -> statusFilter == null || a.getStatus() == statusFilter)
			.toList();

		long reserved = 0;
		long dispatched = 0;
		long fulfilled = 0;
		long cancelled = 0;
		Map<String, UnitQuantityAccumulator> unitAcc = new LinkedHashMap<>();
		List<AllocationReportDTO> rows = new ArrayList<>(allocations.size());

		for (Allocation a : allocations) {
			AllocationStatus st = a.getStatus();
			if (st == AllocationStatus.CANCELLED) {
				cancelled++;
			} else if (st == AllocationStatus.FULFILLED) {
				fulfilled++;
			} else if (st == AllocationStatus.DISPATCHED || st == AllocationStatus.DELIVERED) {
				dispatched++;
			} else {
				reserved++;
			}

			DispatchTask dt = a.getDispatchTask();
			DeliveryProof dp = dt != null ? dt.getDeliveryProof() : null;
			PartnerOrganization partner = a.getOffer().getPartner();
			AidNeed need = a.getNeed();
			ResourceOffer offer = a.getOffer();

			rows.add(new AllocationReportDTO(
				a.getId(),
				need.getId(),
				offer.getId(),
				partner != null ? partner.getId() : null,
				partner != null ? partner.getName() : null,
				need.getCategory(),
				offer.getResourceName(),
				safeQty(a.getAllocatedQty()),
				need.getUnit(),
				need.getArea(),
				a.getCreatedAt(),
				st,
				dt != null ? dt.getStatus().name() : null,
				dp != null ? dp.getVerificationStatus() : null,
				dp != null ? dp.getConfirmedAt() : null
			));

			if (st != AllocationStatus.CANCELLED) {
				UnitQuantityAccumulator acc = unitAcc.computeIfAbsent(
					unitKey(need.getCategory(), need.getUnit()),
					k -> new UnitQuantityAccumulator(need.getCategory(), need.getUnit())
				);
				if (st == AllocationStatus.FULFILLED) {
					acc.addAllocation(BigDecimal.ZERO, safeQty(a.getAllocatedQty()));
				} else {
					acc.addAllocation(safeQty(a.getAllocatedQty()), BigDecimal.ZERO);
				}
			}
		}

		Comparator<AllocationReportDTO> comp = switch (sortSpec.field()) {
			case "allocatedQuantity" -> Comparator.comparing(AllocationReportDTO::getAllocatedQuantity);
			case "status" -> Comparator.comparing(r -> r.getStatus().name());
			case "id" -> Comparator.comparing(AllocationReportDTO::getAllocationId);
			default -> Comparator.comparing(AllocationReportDTO::getCreatedAt, Comparator.nullsLast(Comparator.naturalOrder()));
		};
		rows.sort(ReportValidationSupport.maybeReverse(comp, sortSpec.direction())
			.thenComparing(AllocationReportDTO::getAllocationId));

		long eligibleNonCancelled = reserved + dispatched + fulfilled;
		BigDecimal fulfilmentRate = eligibleNonCancelled == 0
			? null
			: BigDecimal.valueOf(fulfilled)
				.multiply(HUNDRED)
				.divide(BigDecimal.valueOf(eligibleNonCancelled), 2, RoundingMode.HALF_UP);

		Map<String, Object> summary = new LinkedHashMap<>();
		summary.put("totalAllocations", allocations.size());
		summary.put("reservedAllocations", reserved);
		summary.put("dispatchedAllocations", dispatched);
		summary.put("fulfilledAllocations", fulfilled);
		summary.put("cancelledAllocations", cancelled);
		summary.put("activeAllocations", reserved + dispatched);
		summary.put("eligibleNonCancelledAllocations", eligibleNonCancelled);
		summary.put("allocationFulfilmentRate", fulfilmentRate);
		summary.put("denominatorDescription", "Fulfilled allocations divided by non-cancelled allocations");

		List<StatusCountDTO> dist = List.of(
			new StatusCountDTO(AllocationStatus.RESERVED.name(), "Reserved", reserved),
			new StatusCountDTO(AllocationStatus.DISPATCHED.name(), "Dispatched", dispatched),
			new StatusCountDTO(AllocationStatus.FULFILLED.name(), "Fulfilled", fulfilled),
			new StatusCountDTO(AllocationStatus.CANCELLED.name(), "Cancelled", cancelled)
		);

		return paginate(rows, page, size, summary, dist, toUnitSummaries(unitAcc), filter, now);
	}

	@Override
	@Transactional(readOnly = true)
	public PagedReportResponseDTO<DeliveryPerformanceDTO> getDeliveryPerformanceReport(
			String coordinatorEmail,
			ReportFilterDTO rawFilter,
			int page,
			int size,
			String sort) {
		ReportValidationSupport.validatePagination(page, size);
		ReportFilterDTO filter = ReportValidationSupport.normalizeAndPopulateBounds(
			rawFilter,
			"Physical delivery timestamp (deliveredAt), falling back to planned delivery deadline for pending tasks"
		);
		authorizeReportActor(coordinatorEmail, filter);
		validateReferencedActors(filter);
		DispatchStatus statusFilter = ReportValidationSupport.parseDispatchStatus(filter.getStatus());
		DeliveryVerificationStatus verifFilter = filter.getVerificationStatus() != null
			? DeliveryVerificationStatus.valueOf(filter.getVerificationStatus())
			: null;
		VerificationMethod methodFilter = filter.getVerificationMethod() != null
			? VerificationMethod.valueOf(filter.getVerificationMethod())
			: null;
		ReportValidationSupport.SortSpec sortSpec = ReportValidationSupport.parseSort(
			sort, "deliveredAt", Sort.Direction.DESC, DELIVERY_SORTS
		);
		LocalDateTime now = LocalDateTime.now();

		List<DispatchTask> tasks = dispatchTaskRepo.findAllWithDetailsForReports().stream()
			.filter(d -> {
				LocalDateTime refTs = d.getDeliveredAt() != null
					? d.getDeliveredAt()
					: coalesceTs(DispatchSupport.effectiveDeliveryDeadline(d), d.getCreatedAt());
				return ReportValidationSupport.withinRange(refTs, filter);
			})
			.filter(d -> matchesDispatchScopeFilter(d, filter))
			.filter(d -> statusFilter == null || d.getStatus() == statusFilter)
			.filter(d -> {
				DeliveryProof dp = d.getDeliveryProof();
				if (verifFilter != null && (dp == null || dp.getVerificationStatus() != verifFilter)) {
					return false;
				}
				return methodFilter == null || (dp != null && dp.getVerificationMethod() == methodFilter);
			})
			.toList();

		long totalApplicable = 0;
		long physicallyDelivered = 0;
		long verifiedDeliveries = 0;
		long awaitingVerification = 0;
		long onTimeCount = 0;
		long lateCount = 0;
		long overdueCount = 0;
		long rejectedEvidenceCount = 0;
		long unresolvedDiscrepancyCount = 0;
		long invalidSequenceCount = 0;

		BigDecimal sumLateDeliveryHours = BigDecimal.ZERO;
		BigDecimal sumVerificationDelayHours = BigDecimal.ZERO;
		long verifiedDelaySampleCount = 0;

		List<DeliveryPerformanceDTO> rows = new ArrayList<>(tasks.size());
		for (DispatchTask d : tasks) {
			Allocation alloc = d.getAllocation();
			AidNeed need = alloc.getNeed();
			ResourceOffer offer = alloc.getOffer();
			PartnerOrganization partner = offer.getPartner();
			User vol = d.getVolunteer();
			DeliveryProof dp = d.getDeliveryProof();
			DeliveryVerificationStatus vStatus = dp != null ? dp.getVerificationStatus() : null;
			VerificationMethod vMethod = dp != null ? dp.getVerificationMethod() : null;
			LocalDateTime deadline = DispatchSupport.effectiveDeliveryDeadline(d);
			LocalDateTime deliveredAt = d.getDeliveredAt();
			LocalDateTime confirmedAt = dp != null ? dp.getConfirmedAt() : null;

			boolean isCancelled = d.getStatus() == DispatchStatus.CANCELLED;
			if (!isCancelled) {
				totalApplicable++;
			}

			boolean isVerified = !isCancelled && (d.getStatus() == DispatchStatus.CONFIRMED
				|| vStatus == DeliveryVerificationStatus.VERIFIED);
			boolean hasPhysicalDelivery = !isCancelled && deliveredAt != null;
			boolean isOverdue = DispatchSupport.isOverdue(d, now);

			if (isOverdue) {
				overdueCount++;
			}
			if (hasPhysicalDelivery) {
				physicallyDelivered++;
			}
			if (isVerified) {
				verifiedDeliveries++;
			} else if (d.getStatus() == DispatchStatus.DELIVERED) {
				awaitingVerification++;
			}
			if (!isCancelled && vStatus == DeliveryVerificationStatus.REJECTED) {
				rejectedEvidenceCount++;
			}
			if (!isCancelled && d.isHasDiscrepancy() && !d.isDiscrepancyResolved()) {
				unresolvedDiscrepancyCount++;
			}

			boolean invalidSeq = (deliveredAt != null && d.getPickedUpAt() != null && deliveredAt.isBefore(d.getPickedUpAt()))
				|| (confirmedAt != null && deliveredAt != null && confirmedAt.isBefore(deliveredAt));
			if (invalidSeq) {
				invalidSequenceCount++;
			}

			Boolean onTime = null;
			BigDecimal deliveryDelayHrs = null;
			if (hasPhysicalDelivery && deadline != null) {
				if (!deliveredAt.isAfter(deadline)) {
					onTime = Boolean.TRUE;
					deliveryDelayHrs = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
					onTimeCount++;
				} else {
					onTime = Boolean.FALSE;
					long mins = Duration.between(deadline, deliveredAt).toMinutes();
					deliveryDelayHrs = BigDecimal.valueOf(mins).divide(MINUTES_PER_HOUR, 2, RoundingMode.HALF_UP);
					lateCount++;
					sumLateDeliveryHours = sumLateDeliveryHours.add(deliveryDelayHrs);
				}
			}

			BigDecimal verifDelayHrs = null;
			if (isVerified && confirmedAt != null && deliveredAt != null && !confirmedAt.isBefore(deliveredAt)) {
				long mins = Duration.between(deliveredAt, confirmedAt).toMinutes();
				verifDelayHrs = BigDecimal.valueOf(mins).divide(MINUTES_PER_HOUR, 2, RoundingMode.HALF_UP);
				verifiedDelaySampleCount++;
				sumVerificationDelayHours = sumVerificationDelayHours.add(verifDelayHrs);
			}

			BigDecimal pendingAgeHrs = null;
			if (d.getStatus() == DispatchStatus.DELIVERED && !isVerified && deliveredAt != null) {
				long mins = Math.max(0L, Duration.between(deliveredAt, now).toMinutes());
				pendingAgeHrs = BigDecimal.valueOf(mins).divide(MINUTES_PER_HOUR, 2, RoundingMode.HALF_UP);
			}

			BigDecimal verifiedQty = isVerified ? safeQty(alloc.getAllocatedQty()) : BigDecimal.ZERO;

			rows.add(new DeliveryPerformanceDTO(
				d.getId(),
				alloc.getId(),
				offer.getResourceName(),
				need.getCategory(),
				partner != null ? partner.getName() : null,
				vol != null ? vol.getName() : null,
				safeQty(alloc.getAllocatedQty()),
				d.getReportedDeliveredQty(),
				verifiedQty,
				need.getUnit(),
				need.getArea(),
				d.getPlannedPickupAt(),
				d.getPickedUpAt(),
				deadline,
				deliveredAt,
				confirmedAt,
				d.getStatus(),
				vStatus,
				vMethod,
				onTime,
				isOverdue,
				deliveryDelayHrs,
				verifDelayHrs,
				pendingAgeHrs,
				d.isHasDiscrepancy(),
				d.isHasDiscrepancy() && !d.isDiscrepancyResolved(),
				invalidSeq
			));
		}

		Comparator<DeliveryPerformanceDTO> comp = switch (sortSpec.field()) {
			case "plannedDeliveryAt" -> Comparator.comparing(DeliveryPerformanceDTO::getPlannedDeliveryAt, Comparator.nullsLast(Comparator.naturalOrder()));
			case "verificationTimestamp" -> Comparator.comparing(DeliveryPerformanceDTO::getVerificationTimestamp, Comparator.nullsLast(Comparator.naturalOrder()));
			case "deliveryDelayHours" -> Comparator.comparing(DeliveryPerformanceDTO::getDeliveryDelayHours, Comparator.nullsLast(Comparator.naturalOrder()));
			case "verificationDelayHours" -> Comparator.comparing(DeliveryPerformanceDTO::getVerificationDelayHours, Comparator.nullsLast(Comparator.naturalOrder()));
			case "id" -> Comparator.comparing(DeliveryPerformanceDTO::getDispatchId);
			default -> Comparator.comparing(DeliveryPerformanceDTO::getActualDeliveryAt, Comparator.nullsLast(Comparator.naturalOrder()));
		};
		rows.sort(ReportValidationSupport.maybeReverse(comp, sortSpec.direction())
			.thenComparing(DeliveryPerformanceDTO::getDispatchId));

		long evaluatedDeadlines = onTimeCount + lateCount;
		BigDecimal onTimeRate = evaluatedDeadlines == 0
			? null
			: BigDecimal.valueOf(onTimeCount).multiply(HUNDRED).divide(BigDecimal.valueOf(evaluatedDeadlines), 2, RoundingMode.HALF_UP);
		BigDecimal avgLateHours = lateCount == 0
			? null
			: sumLateDeliveryHours.divide(BigDecimal.valueOf(lateCount), 2, RoundingMode.HALF_UP);
		BigDecimal avgVerifDelayHours = verifiedDelaySampleCount == 0
			? null
			: sumVerificationDelayHours.divide(BigDecimal.valueOf(verifiedDelaySampleCount), 2, RoundingMode.HALF_UP);

		Map<String, Object> summary = new LinkedHashMap<>();
		summary.put("totalApplicableTasks", totalApplicable);
		summary.put("physicallyDeliveredTasks", physicallyDelivered);
		summary.put("verifiedDeliveries", verifiedDeliveries);
		summary.put("awaitingVerification", awaitingVerification);
		summary.put("onTimeDeliveries", onTimeCount);
		summary.put("lateDeliveries", lateCount);
		summary.put("evaluatedDeadlineDeliveries", evaluatedDeadlines);
		summary.put("onTimeDeliveryRate", onTimeRate);
		summary.put("averageLateDeliveryDelayHours", avgLateHours);
		summary.put("averageVerificationDelayHours", avgVerifDelayHours);
		summary.put("currentlyOverdueTasks", overdueCount);
		summary.put("rejectedDeliveryEvidence", rejectedEvidenceCount);
		summary.put("unresolvedDiscrepancies", unresolvedDiscrepancyCount);
		summary.put("invalidTimestampSequenceCount", invalidSequenceCount);
		summary.put(
			"scheduleBasisNote",
			"Evaluated against the latest planned delivery deadline stored on DispatchTask (historical schedule revision diffs are recorded only in audit events)."
		);

		List<StatusCountDTO> dist = List.of(
			new StatusCountDTO("ON_TIME", "On-Time Deliveries", onTimeCount),
			new StatusCountDTO("LATE", "Late Deliveries", lateCount),
			new StatusCountDTO("VERIFIED", "Verified Deliveries", verifiedDeliveries),
			new StatusCountDTO("UNVERIFIED", "Delivered Awaiting Verification", awaitingVerification)
		);

		return paginate(rows, page, size, summary, dist, List.of(), filter, now);
	}

	@Override
	@Transactional(readOnly = true)
	public PagedReportResponseDTO<FulfilmentReportDTO> getVerifiedFulfilmentReport(
			String coordinatorEmail,
			ReportFilterDTO rawFilter,
			int page,
			int size,
			String sort) {
		ReportValidationSupport.validatePagination(page, size);
		ReportFilterDTO prelim = ReportValidationSupport.normalizeAndPopulateBounds(rawFilter, "");
		authorizeReportActor(coordinatorEmail, prelim);
		String mode = prelim.getMode() != null ? prelim.getMode() : "COHORT";
		if (!"COHORT".equals(mode) && !"VERIFICATION_ACTIVITY".equals(mode)) {
			throw new BadRequestException("Invalid fulfilment report mode '" + mode + "'. Allowed: COHORT, VERIFICATION_ACTIVITY.");
		}
		prelim.setMode(mode);
		prelim.setDateBasis("VERIFICATION_ACTIVITY".equals(mode)
			? "Successful delivery verification timestamp (DeliveryProof.confirmedAt) within selected period"
			: "Community need creation date (AidNeed.createdAt) cohort with current verified fulfilment as of report generation");

		NeedStatus statusFilter = ReportValidationSupport.parseNeedStatus(prelim.getStatus());
		if (statusFilter != null && EXCLUDED_FULFILMENT_STATUSES.contains(statusFilter)) {
			throw new BadRequestException("Excluded need status '" + statusFilter.name() + "' cannot be queried in Verified Fulfilment Report.");
		}
		ReportValidationSupport.SortSpec sortSpec = ReportValidationSupport.parseSort(
			sort, "createdAt", Sort.Direction.DESC, FULFILMENT_SORTS
		);
		LocalDateTime now = LocalDateTime.now();

		Map<Long, BigDecimal> reservedByNeed = toIdBigDecimalMap(allocationRepo.sumActiveReservedGroupedByNeedId());
		Map<Long, BigDecimal> verifiedByNeed = toIdBigDecimalMap(allocationRepo.sumVerifiedDeliveredGroupedByNeedId());
		Map<Long, LocalDateTime> latestVerifByNeed = toIdDateTimeMap(allocationRepo.findLatestVerificationDateGroupedByNeedId());

		List<AidNeed> eligibleNeeds;
		long periodVerifiedDeliveryCount = 0;
		Map<String, UnitQuantityAccumulator> periodUnitAcc = new LinkedHashMap<>();

		if ("COHORT".equals(mode)) {
			eligibleNeeds = aidNeedRepo.findAllOrderByCreatedAtDesc().stream()
				.filter(n -> !EXCLUDED_FULFILMENT_STATUSES.contains(n.getStatus()))
				.filter(n -> ReportValidationSupport.withinRange(n.getCreatedAt(), prelim))
				.filter(n -> matchesTextAndCategory(n.getCategory(), n.getUnit(), n.getArea(), prelim))
				.filter(n -> statusFilter == null || n.getStatus() == statusFilter)
				.toList();
		} else {
			Set<Long> needIdsInPeriod = new HashSet<>();
			Map<Long, AidNeed> needMap = new LinkedHashMap<>();
			for (DispatchTask d : dispatchTaskRepo.findAllWithDetailsForReports()) {
				DeliveryProof dp = d.getDeliveryProof();
				boolean isVerified = d.getStatus() == DispatchStatus.CONFIRMED
					|| (dp != null && dp.getVerificationStatus() == DeliveryVerificationStatus.VERIFIED);
				if (!isVerified) {
					continue;
				}
				LocalDateTime verifiedAt = dp != null ? dp.getConfirmedAt() : d.getDeliveredAt();
				if (!ReportValidationSupport.withinRange(verifiedAt, prelim)) {
					continue;
				}
				Allocation alloc = d.getAllocation();
				AidNeed need = alloc.getNeed();
				if (EXCLUDED_FULFILMENT_STATUSES.contains(need.getStatus())) {
					continue;
				}
				if (!matchesTextAndCategory(need.getCategory(), need.getUnit(), need.getArea(), prelim)) {
					continue;
				}
				if (statusFilter != null && need.getStatus() != statusFilter) {
					continue;
				}
				periodVerifiedDeliveryCount++;
				UnitQuantityAccumulator pAcc = periodUnitAcc.computeIfAbsent(
					unitKey(need.getCategory(), need.getUnit()),
					k -> new UnitQuantityAccumulator(need.getCategory(), need.getUnit())
				);
				pAcc.addNeed(BigDecimal.ZERO, BigDecimal.ZERO, safeQty(alloc.getAllocatedQty()), BigDecimal.ZERO);

				if (needIdsInPeriod.add(need.getId())) {
					needMap.put(need.getId(), need);
				}
			}
			eligibleNeeds = new ArrayList<>(needMap.values());
		}

		NeedCohortStats stats = computeNeedCohortStats(eligibleNeeds, verifiedByNeed, now);
		Map<String, UnitQuantityAccumulator> cohortUnitAcc = new LinkedHashMap<>();
		List<FulfilmentReportDTO> rows = new ArrayList<>(eligibleNeeds.size());

		for (AidNeed n : eligibleNeeds) {
			BigDecimal req = safeQty(n.getQuantity());
			BigDecimal res = safeQty(reservedByNeed.get(n.getId()));
			BigDecimal ver = safeQty(verifiedByNeed.get(n.getId()));
			BigDecimal remUnfulfilled = req.subtract(ver);
			BigDecimal remAllocatable = req.subtract(res).subtract(ver);
			BigDecimal pct = computeRatioPct(ver, req);

			rows.add(new FulfilmentReportDTO(
				n.getId(),
				n.getCategory(),
				n.getArea(),
				req,
				n.getUnit(),
				res,
				ver,
				remUnfulfilled,
				remAllocatable,
				pct,
				n.getStatus(),
				n.getCreatedAt(),
				n.getVerifiedAt(),
				latestVerifByNeed.get(n.getId())
			));

			UnitQuantityAccumulator acc = cohortUnitAcc.computeIfAbsent(
				unitKey(n.getCategory(), n.getUnit()),
				k -> new UnitQuantityAccumulator(n.getCategory(), n.getUnit())
			);
			acc.addNeed(req, res, ver, remUnfulfilled);
		}

		Comparator<FulfilmentReportDTO> comp = switch (sortSpec.field()) {
			case "verifiedFulfilmentPercentage" -> Comparator.comparing(FulfilmentReportDTO::getVerifiedFulfilmentPercentage);
			case "remainingUnfulfilledQuantity" -> Comparator.comparing(FulfilmentReportDTO::getRemainingUnfulfilledQuantity);
			case "verificationDate" -> Comparator.comparing(FulfilmentReportDTO::getVerificationDate, Comparator.nullsLast(Comparator.naturalOrder()));
			case "id" -> Comparator.comparing(FulfilmentReportDTO::getNeedId);
			default -> Comparator.comparing(FulfilmentReportDTO::getCreatedAt, Comparator.nullsLast(Comparator.naturalOrder()));
		};
		rows.sort(ReportValidationSupport.maybeReverse(comp, sortSpec.direction())
			.thenComparing(FulfilmentReportDTO::getNeedId));

		Map<String, Object> summary = new LinkedHashMap<>();
		summary.put("mode", mode);
		summary.put("eligibleVerifiedNeeds", eligibleNeeds.size());
		summary.put("fullyFulfilledNeeds", stats.fullyFulfilledCount);
		summary.put("partiallyFulfilledNeeds", stats.partiallyFulfilledCount);
		if ("COHORT".equals(mode)) {
			summary.put("averageVerifiedNeedFulfilmentPercentage", stats.averageFulfilmentPct);
			summary.put("fullyFulfilledNeedRate", stats.fullyFulfilledRate);
			summary.put("metricLabel", "Current verified fulfilment of the selected need cohort");
		} else {
			summary.put("periodVerifiedDeliveryCount", periodVerifiedDeliveryCount);
			summary.put("averageVerifiedNeedFulfilmentPercentage", null);
			summary.put("fullyFulfilledNeedRate", null);
			summary.put(
				"metricLabel",
				"Verification activity during the selected period (period-only deliveries are not divided by unrelated total needs)"
			);
		}

		Map<String, UnitQuantityAccumulator> finalUnitMap = "VERIFICATION_ACTIVITY".equals(mode) ? periodUnitAcc : cohortUnitAcc;
		return paginate(rows, page, size, summary, List.of(), toUnitSummaries(finalUnitMap), prelim, now);
	}

	@Override
	@Transactional(readOnly = true)
	public PagedReportResponseDTO<PartnerContributionReportDTO> getPartnerContributionReport(
			String coordinatorEmail,
			ReportFilterDTO rawFilter,
			int page,
			int size,
			String sort) {
		ReportValidationSupport.validatePagination(page, size);
		ReportFilterDTO filter = ReportValidationSupport.normalizeAndPopulateBounds(
			rawFilter,
			"Verified deliveries filtered by DeliveryProof.confirmedAt within selected range"
		);
		authorizeReportActor(coordinatorEmail, filter);
		validateReferencedActors(filter);
		VerificationStatus orgStatusFilter = ReportValidationSupport.parsePartnerVerificationStatus(filter.getStatus());
		ReportValidationSupport.SortSpec sortSpec = ReportValidationSupport.parseSort(
			sort, "verifiedDeliveryCount", Sort.Direction.DESC, PARTNER_SORTS
		);
		LocalDateTime now = LocalDateTime.now();

		boolean coordinatorScoped = filter.getScopedAreaKeys() != null;
		List<PartnerOrganization> partners = (coordinatorScoped && filter.getScopedAreaKeys().isEmpty())
			? List.of()
			: partnerRepo.findAllOrderByNameAsc().stream()
				.filter(p -> !coordinatorScoped || p.getVerificationStatus() == VerificationStatus.VERIFIED)
				.filter(p -> filter.getPartnerId() == null || p.getId().equals(filter.getPartnerId()))
				.filter(p -> orgStatusFilter == null || p.getVerificationStatus() == orgStatusFilter)
				.filter(p -> matchesArea(p.getServiceArea(), filter.getArea()))
				.filter(p -> !coordinatorScoped || matchesAssignedScope(p.getServiceArea(), filter))
				.toList();

		List<ResourceOffer> allOffers = resourceOfferRepo.findAllWithPartnerForReports();
		List<Allocation> allAllocs = allocationRepo.findAllWithDetailsForReports();
		Map<Long, BigDecimal> verifiedByOffer = toIdBigDecimalMap(allocationRepo.sumVerifiedDeliveredGroupedByAllOffers());

		Map<Long, List<ResourceOffer>> offersByPartner = new HashMap<>();
		for (ResourceOffer o : allOffers) {
			if (matchesTextAndCategory(o.getCategory(), o.getUnit(), null, filter) && o.getPartner() != null) {
				offersByPartner.computeIfAbsent(o.getPartner().getId(), k -> new ArrayList<>()).add(o);
			}
		}

		Map<Long, Long> activeAllocsByPartner = new HashMap<>();
		Map<Long, Long> verifiedDeliveriesByPartner = new HashMap<>();
		Map<Long, Map<String, UnitQuantityAccumulator>> qtyAccByPartner = new HashMap<>();

		for (Allocation a : allAllocs) {
			PartnerOrganization p = a.getOffer().getPartner();
			if (p == null) {
				continue;
			}
			if (!matchesTextAndCategory(a.getNeed().getCategory(), a.getNeed().getUnit(), a.getNeed().getArea(), filter)) {
				continue;
			}
			if (a.getStatus() != AllocationStatus.CANCELLED && a.getStatus() != AllocationStatus.FULFILLED) {
				activeAllocsByPartner.merge(p.getId(), 1L, Long::sum);
			}
			DispatchTask dt = a.getDispatchTask();
			DeliveryProof dp = dt != null ? dt.getDeliveryProof() : null;
			boolean isVerified = a.getStatus() == AllocationStatus.FULFILLED
				|| (dt != null && (dt.getStatus() == DispatchStatus.CONFIRMED
					|| (dp != null && dp.getVerificationStatus() == DeliveryVerificationStatus.VERIFIED)));
			if (isVerified && ReportValidationSupport.withinRange(dp != null ? dp.getConfirmedAt() : a.getUpdatedAt(), filter)) {
				verifiedDeliveriesByPartner.merge(p.getId(), 1L, Long::sum);
				Map<String, UnitQuantityAccumulator> pAcc = qtyAccByPartner.computeIfAbsent(p.getId(), k -> new LinkedHashMap<>());
				UnitQuantityAccumulator acc = pAcc.computeIfAbsent(
					unitKey(a.getNeed().getCategory(), a.getNeed().getUnit()),
					k -> new UnitQuantityAccumulator(a.getNeed().getCategory(), a.getNeed().getUnit())
				);
				acc.addNeed(BigDecimal.ZERO, BigDecimal.ZERO, safeQty(a.getAllocatedQty()), BigDecimal.ZERO);
			}
		}

		List<PartnerContributionReportDTO> rows = new ArrayList<>();
		long totalVerifiedDeliveries = 0;
		for (PartnerOrganization p : partners) {
			List<ResourceOffer> pOffers = offersByPartner.getOrDefault(p.getId(), List.of());
			long verifiedDeliv = verifiedDeliveriesByPartner.getOrDefault(p.getId(), 0L);
			totalVerifiedDeliveries += verifiedDeliv;

			// Compute unit-valid utilization: only if offers share a single unit, sum verified/offered; otherwise average per-offer verified utilization!
			BigDecimal utilizationPct = computeCompatiblePartnerUtilization(pOffers, verifiedByOffer);

			rows.add(new PartnerContributionReportDTO(
				p.getId(),
				p.getName(),
				p.getType(),
				p.getServiceArea(),
				p.getVerificationStatus(),
				pOffers.size(),
				activeAllocsByPartner.getOrDefault(p.getId(), 0L),
				verifiedDeliv,
				utilizationPct,
				toUnitSummaries(qtyAccByPartner.getOrDefault(p.getId(), Map.of()))
			));
		}

		Comparator<PartnerContributionReportDTO> comp = switch (sortSpec.field()) {
			case "publishedOfferCount" -> Comparator.comparingLong(PartnerContributionReportDTO::getPublishedOfferCount);
			case "organizationName" -> Comparator.comparing(PartnerContributionReportDTO::getOrganizationName, String.CASE_INSENSITIVE_ORDER);
			case "id" -> Comparator.comparing(PartnerContributionReportDTO::getOrganizationId);
			default -> Comparator.comparingLong(PartnerContributionReportDTO::getVerifiedDeliveryCount);
		};
		rows.sort(ReportValidationSupport.maybeReverse(comp, sortSpec.direction())
			.thenComparing(PartnerContributionReportDTO::getOrganizationName, String.CASE_INSENSITIVE_ORDER));

		Map<String, Object> summary = new LinkedHashMap<>();
		summary.put("organizationCount", rows.size());
		summary.put("verifiedOrganizationCount", partners.stream().filter(p -> p.getVerificationStatus() == VerificationStatus.VERIFIED).count());
		summary.put("totalVerifiedDeliveries", totalVerifiedDeliveries);

		return paginate(rows, page, size, summary, List.of(), List.of(), filter, now);
	}

	@Override
	@Transactional(readOnly = true)
	public PagedReportResponseDTO<VolunteerActivityReportDTO> getVolunteerActivityReport(
			String coordinatorEmail,
			ReportFilterDTO rawFilter,
			int page,
			int size,
			String sort) {
		ReportValidationSupport.validatePagination(page, size);
		ReportFilterDTO filter = ReportValidationSupport.normalizeAndPopulateBounds(
			rawFilter,
			"Dispatch assignment/delivery/verification activity within selected date window"
		);
		authorizeReportActor(coordinatorEmail, filter);
		validateReferencedActors(filter);
		ReportValidationSupport.SortSpec sortSpec = ReportValidationSupport.parseSort(
			sort, "verifiedDeliveryCount", Sort.Direction.DESC, VOLUNTEER_SORTS
		);
		LocalDateTime now = LocalDateTime.now();

		boolean emptyCoordScope = filter.getScopedAreaKeys() != null && filter.getScopedAreaKeys().isEmpty();
		List<User> volunteers = emptyCoordScope
			? List.of()
			: userRepo.findByRoleOrderByNameAsc(Role.VOLUNTEER).stream()
				.filter(v -> filter.getVolunteerId() == null || v.getId().equals(filter.getVolunteerId()))
				.toList();

		List<DispatchTask> tasks = dispatchTaskRepo.findAllWithDetailsForReports().stream()
			.filter(d -> d.getVolunteer() != null)
			.filter(d -> matchesDispatchScopeFilter(d, filter))
			.filter(d -> {
				LocalDateTime refTs = coalesceTs(
					d.getDeliveryProof() != null ? d.getDeliveryProof().getConfirmedAt() : null,
					coalesceTs(d.getDeliveredAt(), coalesceTs(d.getAssignedAt(), d.getCreatedAt()))
				);
				return ReportValidationSupport.withinRange(refTs, filter);
			})
			.toList();

		Map<Long, List<DispatchTask>> tasksByVolunteer = new HashMap<>();
		for (DispatchTask t : tasks) {
			tasksByVolunteer.computeIfAbsent(t.getVolunteer().getId(), k -> new ArrayList<>()).add(t);
		}

		Map<Long, Map<String, Long>> auditActionCounts = new HashMap<>();
		for (Object[] row : auditEventRepo.countHistoricalActionsByActor(List.of("TASK_ACCEPTED", "TASK_DECLINED"))) {
			Long actorId = (Long) row[0];
			String action = (String) row[1];
			Long cnt = row[2] != null ? ((Number) row[2]).longValue() : 0L;
			auditActionCounts.computeIfAbsent(actorId, k -> new HashMap<>()).put(action, cnt);
		}

		List<VolunteerActivityReportDTO> rows = new ArrayList<>(volunteers.size());
		long totalVerifiedAll = 0;
		long totalOverdueAll = 0;
		long activeVols = 0;

		for (User v : volunteers) {
			List<DispatchTask> vTasks = tasksByVolunteer.getOrDefault(v.getId(), List.of());
			long assigned = 0;
			long accepted = 0;
			long declined = 0;
			long pickedUp = 0;
			long physicallyDelivered = 0;
			long verified = 0;
			long pendingVerif = 0;
			long overdue = 0;
			long onTime = 0;
			long late = 0;

			for (DispatchTask d : vTasks) {
				DispatchStatus st = d.getStatus();
				DeliveryProof dp = d.getDeliveryProof();
				if (st == DispatchStatus.ASSIGNED || st == DispatchStatus.PENDING) {
					assigned++;
				} else if (st == DispatchStatus.ACCEPTED) {
					accepted++;
				} else if (st == DispatchStatus.DECLINED) {
					declined++;
				} else if (st == DispatchStatus.PICKED_UP) {
					pickedUp++;
				} else if (st == DispatchStatus.DELIVERED) {
					pendingVerif++;
				}

				if (d.getDeliveredAt() != null && st != DispatchStatus.CANCELLED) {
					physicallyDelivered++;
					LocalDateTime deadline = DispatchSupport.effectiveDeliveryDeadline(d);
					if (deadline != null) {
						if (!d.getDeliveredAt().isAfter(deadline)) {
							onTime++;
						} else {
							late++;
						}
					}
				}
				if (st == DispatchStatus.CONFIRMED || (dp != null && dp.getVerificationStatus() == DeliveryVerificationStatus.VERIFIED)) {
					verified++;
				}
				if (DispatchSupport.isOverdue(d, now)) {
					overdue++;
				}
			}

			if (assigned + accepted + pickedUp > 0) {
				activeVols++;
			}
			totalVerifiedAll += verified;
			totalOverdueAll += overdue;

			long evalCount = onTime + late;
			BigDecimal onTimeRate = evalCount == 0
				? null
				: BigDecimal.valueOf(onTime).multiply(HUNDRED).divide(BigDecimal.valueOf(evalCount), 2, RoundingMode.HALF_UP);

			Map<String, Long> hist = auditActionCounts.getOrDefault(v.getId(), Map.of());
			rows.add(new VolunteerActivityReportDTO(
				v.getId(),
				v.getName(),
				assigned,
				accepted,
				declined,
				pickedUp,
				physicallyDelivered,
				verified,
				pendingVerif,
				overdue,
				onTime,
				late,
				onTimeRate,
				hist.getOrDefault("TASK_ACCEPTED", 0L),
				hist.getOrDefault("TASK_DECLINED", 0L)
			));
		}

		Comparator<VolunteerActivityReportDTO> comp = switch (sortSpec.field()) {
			case "physicallyDeliveredTaskCount" -> Comparator.comparingLong(VolunteerActivityReportDTO::getPhysicallyDeliveredTaskCount);
			case "currentlyOverdueTaskCount" -> Comparator.comparingLong(VolunteerActivityReportDTO::getCurrentlyOverdueTaskCount);
			case "volunteerName" -> Comparator.comparing(VolunteerActivityReportDTO::getVolunteerName, String.CASE_INSENSITIVE_ORDER);
			case "id" -> Comparator.comparing(VolunteerActivityReportDTO::getVolunteerId);
			default -> Comparator.comparingLong(VolunteerActivityReportDTO::getVerifiedDeliveryCount);
		};
		rows.sort(ReportValidationSupport.maybeReverse(comp, sortSpec.direction())
			.thenComparing(VolunteerActivityReportDTO::getVolunteerName, String.CASE_INSENSITIVE_ORDER));

		Map<String, Object> summary = new LinkedHashMap<>();
		summary.put("totalVolunteers", volunteers.size());
		summary.put("activeVolunteers", activeVols);
		summary.put("totalVerifiedDeliveries", totalVerifiedAll);
		summary.put("currentlyOverdueTasks", totalOverdueAll);
		summary.put("countBasisNote", "Task counts reflect current dispatch lifecycle states; historicalAcceptedEvents & historicalDeclinedEvents derive from AuditEvent logs.");

		return paginate(rows, page, size, summary, List.of(), List.of(), filter, now);
	}

	@Override
	@Transactional(readOnly = true)
	public TrendReportDTO getTrendReport(
			String coordinatorEmail,
			ReportFilterDTO rawFilter,
			String rawGrouping,
			String rawMetric) {
		ReportFilterDTO filter = ReportValidationSupport.normalizeAndPopulateBounds(
			rawFilter,
			"Actual event timestamps grouped chronologically"
		);
		authorizeReportActor(coordinatorEmail, filter);
		String grouping = rawGrouping != null && !rawGrouping.isBlank()
			? rawGrouping.trim().toUpperCase(Locale.ROOT)
			: "DAILY";
		if (!"DAILY".equals(grouping) && !"WEEKLY".equals(grouping) && !"MONTHLY".equals(grouping)) {
			throw new BadRequestException("Invalid trend grouping '" + grouping + "'. Allowed: DAILY, WEEKLY, MONTHLY.");
		}
		String metric = rawMetric != null && !rawMetric.isBlank()
			? rawMetric.trim().toUpperCase(Locale.ROOT)
			: "ALL";

		LocalDateTime now = LocalDateTime.now();
		LocalDate today = now.toLocalDate();
		LocalDate endDate = filter.getToBoundaryExclusiveOrInclusive() != null
			? (filter.isEndBoundaryExclusive()
				? filter.getToBoundaryExclusiveOrInclusive().toLocalDate().minusDays(1)
				: filter.getToBoundaryExclusiveOrInclusive().toLocalDate())
			: today;
		LocalDate startDate = filter.getFromBoundary() != null
			? filter.getFromBoundary().toLocalDate()
			: switch (grouping) {
				case "WEEKLY" -> endDate.minusWeeks(11).plusDays(0);
				case "MONTHLY" -> YearMonth.from(endDate).minusMonths(5).atDay(1);
				default -> endDate.minusDays(29);
			};

		if (startDate.isAfter(endDate)) {
			throw new BadRequestException("Invalid date range: start date cannot be after end date.");
		}
		long totalDays = ChronoUnit.DAYS.between(startDate, endDate) + 1;
		if ("DAILY".equals(grouping) && totalDays > 180) {
			throw new BadRequestException("Daily trend grouping supports a maximum of 180 days. Use WEEKLY or MONTHLY for wider ranges.");
		}
		if (totalDays > 1096) {
			throw new BadRequestException("Trend date range cannot exceed 3 years.");
		}

		List<TrendReportDTO.TrendPoint> buckets = new ArrayList<>();
		if ("DAILY".equals(grouping)) {
			for (LocalDate d = startDate; !d.isAfter(endDate); d = d.plusDays(1)) {
				buckets.add(new TrendReportDTO.TrendPoint(d, d, d.format(SHORT_DATE_FMT), 0, 0, 0, 0, 0, 0));
			}
		} else if ("WEEKLY".equals(grouping)) {
			LocalDate cur = startDate;
			while (!cur.isAfter(endDate)) {
				LocalDate wEnd = cur.plusDays(6);
				if (wEnd.isAfter(endDate)) {
					wEnd = endDate;
				}
				buckets.add(new TrendReportDTO.TrendPoint(
					cur, wEnd, cur.format(SHORT_DATE_FMT) + "–" + wEnd.format(SHORT_DATE_FMT), 0, 0, 0, 0, 0, 0
				));
				cur = wEnd.plusDays(1);
			}
		} else {
			YearMonth cur = YearMonth.from(startDate);
			YearMonth endYm = YearMonth.from(endDate);
			while (!cur.isAfter(endYm)) {
				LocalDate pStart = cur.atDay(1).isBefore(startDate) ? startDate : cur.atDay(1);
				LocalDate pEnd = cur.atEndOfMonth().isAfter(endDate) ? endDate : cur.atEndOfMonth();
				buckets.add(new TrendReportDTO.TrendPoint(pStart, pEnd, cur.format(MONTH_FMT), 0, 0, 0, 0, 0, 0));
				cur = cur.plusMonths(1);
			}
		}

		for (AidNeed n : aidNeedRepo.findAllOrderByCreatedAtDesc()) {
			if (!matchesTextAndCategory(n.getCategory(), n.getUnit(), n.getArea(), filter)) {
				continue;
			}
			incrementBucket(buckets, n.getCreatedAt(), p -> p.setNeedsRegistered(p.getNeedsRegistered() + 1));
			if (n.getVerifiedAt() != null && !EXCLUDED_FULFILMENT_STATUSES.contains(n.getStatus())) {
				incrementBucket(buckets, n.getVerifiedAt(), p -> p.setNeedsVerified(p.getNeedsVerified() + 1));
			}
		}

		for (ResourceOffer o : resourceOfferRepo.findAllWithPartnerForReports()) {
			if (!matchesOfferFilter(o, filter)) {
				continue;
			}
			incrementBucket(buckets, o.getCreatedAt(), p -> p.setOffersPublished(p.getOffersPublished() + 1));
		}

		for (Allocation a : allocationRepo.findAllWithDetailsForReports()) {
			if (!matchesAllocationFilter(a, filter)) {
				continue;
			}
			incrementBucket(buckets, a.getCreatedAt(), p -> p.setAllocationsCreated(p.getAllocationsCreated() + 1));
		}

		for (DispatchTask d : dispatchTaskRepo.findAllWithDetailsForReports()) {
			if (!matchesDispatchScopeFilter(d, filter) || d.getStatus() == DispatchStatus.CANCELLED) {
				continue;
			}
			if (d.getDeliveredAt() != null) {
				incrementBucket(buckets, d.getDeliveredAt(), p -> p.setDeliveriesCompleted(p.getDeliveriesCompleted() + 1));
			}
			DeliveryProof dp = d.getDeliveryProof();
			boolean isVerified = d.getStatus() == DispatchStatus.CONFIRMED
				|| (dp != null && dp.getVerificationStatus() == DeliveryVerificationStatus.VERIFIED);
			if (isVerified) {
				incrementBucket(
					buckets,
					dp != null && dp.getConfirmedAt() != null ? dp.getConfirmedAt() : d.getDeliveredAt(),
					p -> p.setDeliveriesVerified(p.getDeliveriesVerified() + 1)
				);
			}
		}

		long totalMetric = buckets.stream()
			.mapToLong(p -> p.getNeedsRegistered() + p.getDeliveriesVerified())
			.sum();
		return new TrendReportDTO(grouping, metric, buckets, totalMetric, filter, now);
	}

	@Override
	@Transactional(readOnly = true)
	public ImpactReportDTO getImpactReport(String coordinatorEmail, ReportFilterDTO rawFilter) {
		ReportFilterDTO filter = ReportValidationSupport.normalizeAndPopulateBounds(
			rawFilter,
			"Needs & offers by creation date; verified humanitarian outcomes by verified delivery confirmation"
		);
		authorizeReportActor(coordinatorEmail, filter);
		LocalDateTime now = LocalDateTime.now();

		List<AidNeed> eligibleNeeds = aidNeedRepo.findAllOrderByCreatedAtDesc().stream()
			.filter(n -> !EXCLUDED_FULFILMENT_STATUSES.contains(n.getStatus()))
			.filter(n -> ReportValidationSupport.withinRange(n.getCreatedAt(), filter))
			.filter(n -> matchesTextAndCategory(n.getCategory(), n.getUnit(), n.getArea(), filter))
			.toList();
		Map<Long, BigDecimal> reservedByNeed = toIdBigDecimalMap(allocationRepo.sumActiveReservedGroupedByNeedId());
		Map<Long, BigDecimal> verifiedByNeed = toIdBigDecimalMap(allocationRepo.sumVerifiedDeliveredGroupedByNeedId());

		List<DispatchTask> verifiedDispatches = dispatchTaskRepo.findAllWithDetailsForReports().stream()
			.filter(d -> {
				DeliveryProof dp = d.getDeliveryProof();
				boolean isVerified = d.getStatus() == DispatchStatus.CONFIRMED
					|| (dp != null && dp.getVerificationStatus() == DeliveryVerificationStatus.VERIFIED);
				return isVerified
					&& ReportValidationSupport.withinRange(dp != null ? dp.getConfirmedAt() : d.getDeliveredAt(), filter)
					&& matchesDispatchScopeFilter(d, filter);
			})
			.toList();

		List<ResourceOffer> offers = resourceOfferRepo.findAllWithPartnerForReports().stream()
			.filter(o -> ReportValidationSupport.withinRange(o.getCreatedAt(), filter))
			.filter(o -> matchesOfferFilter(o, filter))
			.toList();
		Map<Long, BigDecimal> reservedByOffer = toIdBigDecimalMap(allocationRepo.sumActiveReservedGroupedByAllOffers());
		Map<Long, BigDecimal> verifiedByOffer = toIdBigDecimalMap(allocationRepo.sumVerifiedDeliveredGroupedByAllOffers());

		List<ImpactReportDTO.SdgSection> sections = new ArrayList<>();
		sections.add(buildSdgSection(
			"SDG 1",
			"No Poverty",
			"Verified community resource needs supported and completed verified humanitarian deliveries.",
			eligibleNeeds, verifiedDispatches, verifiedByNeed, null
		));
		sections.add(buildSdgSection(
			"SDG 2",
			"Zero Hunger",
			"Food-related needs supported, fully fulfilled food needs, and verified food deliveries by compatible units.",
			eligibleNeeds, verifiedDispatches, verifiedByNeed, Set.of(ResourceCategory.FOOD.name())
		));
		sections.add(buildSdgSection(
			"SDG 3",
			"Good Health and Well-being",
			"Hygiene and medical supply needs supported and verified health-related deliveries.",
			eligibleNeeds, verifiedDispatches, verifiedByNeed,
			Set.of(ResourceCategory.HYGIENE.name(), ResourceCategory.MEDICAL_SUPPLIES.name())
		));
		sections.add(buildSdgSection(
			"SDG 6",
			"Clean Water and Sanitation",
			"Water-related needs supported and verified water deliveries by compatible units.",
			eligibleNeeds, verifiedDispatches, verifiedByNeed, Set.of(ResourceCategory.WATER.name())
		));

		// SDG 12: Responsible Consumption and Production
		Map<String, UnitQuantityAccumulator> offerUnitAcc = new LinkedHashMap<>();
		BigDecimal sumOfferUtilRatio = BigDecimal.ZERO;
		for (ResourceOffer o : offers) {
			BigDecimal offered = safeQty(o.getQuantity());
			BigDecimal reserved = safeQty(reservedByOffer.get(o.getId()));
			BigDecimal verified = safeQty(verifiedByOffer.get(o.getId()));
			BigDecimal rem = computeRemaining(offered, reserved, verified);
			UnitQuantityAccumulator acc = offerUnitAcc.computeIfAbsent(
				unitKey(o.getCategory(), o.getUnit()),
				k -> new UnitQuantityAccumulator(o.getCategory(), o.getUnit())
			);
			acc.addOffer(offered, reserved, verified, rem);
			if (offered.compareTo(BigDecimal.ZERO) > 0) {
				sumOfferUtilRatio = sumOfferUtilRatio.add(verified.divide(offered, 6, RoundingMode.HALF_UP));
			}
		}
		BigDecimal sdg12UtilPct = offers.isEmpty()
			? null
			: sumOfferUtilRatio.multiply(HUNDRED).divide(BigDecimal.valueOf(offers.size()), 2, RoundingMode.HALF_UP);
		sections.add(new ImpactReportDTO.SdgSection(
			"SDG 12",
			"Responsible Consumption and Production",
			"Verified utilization of published humanitarian offers vs remaining uncommitted inventory.",
			offers.size(),
			0,
			verifiedDispatches.size(),
			sdg12UtilPct,
			toUnitSummaries(offerUnitAcc)
		));

		// SDG 17: Partnerships
		long verifiedPartnersCount = (filter.getScopedAreaKeys() != null && filter.getScopedAreaKeys().isEmpty())
			? 0L
			: partnerRepo.findByVerificationStatus(VerificationStatus.VERIFIED).size();
		Set<Long> contributingPartnerIds = new HashSet<>();
		Set<Long> activeVolunteerIds = new HashSet<>();
		for (DispatchTask d : verifiedDispatches) {
			if (d.getAllocation().getOffer().getPartner() != null) {
				contributingPartnerIds.add(d.getAllocation().getOffer().getPartner().getId());
			}
			if (d.getVolunteer() != null) {
				activeVolunteerIds.add(d.getVolunteer().getId());
			}
		}
		sections.add(new ImpactReportDTO.SdgSection(
			"SDG 17",
			"Partnerships for the Goals",
			"Verified partner organizations, volunteers completing verified deliveries, and joint coordination activities.",
			contributingPartnerIds.size(),
			activeVolunteerIds.size(),
			verifiedDispatches.size(),
			null,
			List.of()
		));

		// Household size band distribution across supported Need records (NO beneficiary multiplication!)
		Map<String, Long> bandCounts = new LinkedHashMap<>();
		for (AidNeed n : eligibleNeeds) {
			String band = n.getHouseholdSizeBand() != null && !n.getHouseholdSizeBand().isBlank()
				? n.getHouseholdSizeBand()
				: "NOT_SPECIFIED";
			bandCounts.merge(band, 1L, Long::sum);
		}
		List<StatusCountDTO> bandDist = bandCounts.entrySet().stream()
			.map(e -> new StatusCountDTO(e.getKey(), e.getKey(), e.getValue()))
			.toList();

		@SuppressWarnings("unchecked")
		List<AreaReportDTO> areaCoverage = getAreaReport(coordinatorEmail, rawFilter, "unmetNeeds,desc").getContent();

		return new ImpactReportDTO(
			"ReliefLink operational indicators aligned with selected SDGs (not official UN SDG measurements). Counts represent coordinated resource records, not unique households or clinical outcomes.",
			sections,
			bandDist,
			areaCoverage,
			verifiedPartnersCount,
			contributingPartnerIds.size(),
			activeVolunteerIds.size(),
			verifiedDispatches.size(),
			filter,
			now
		);
	}

	@Override
	@Transactional(readOnly = true)
	public PagedReportResponseDTO<ContributionDTO> getPartnerOwnContributionsReport(
			String partnerEmail,
			ReportFilterDTO rawFilter,
			int page,
			int size,
			String sort) {
		User user = loadPartnerUser(partnerEmail);
		ReportValidationSupport.validatePagination(page, size);
		ReportFilterDTO filter = ReportValidationSupport.normalizeAndPopulateBounds(
			rawFilter,
			"Own organization verified deliveries filtered by DeliveryProof.confirmedAt"
		);
		// Security: ignore any incoming partnerId parameter; derive strictly from authenticated principal!
		filter.setPartnerId(null);
		ReportValidationSupport.SortSpec sortSpec = ReportValidationSupport.parseSort(
			sort, "confirmedAt", Sort.Direction.DESC, CONTRIBUTION_SORTS
		);
		LocalDateTime now = LocalDateTime.now();

		PartnerOrganization org = partnerRepo.findByUserId(user.getId()).orElse(null);
		if (org == null) {
			Map<String, Object> summary = new LinkedHashMap<>();
			summary.put("organizationProfileExists", false);
			summary.put("verifiedDeliveryCount", 0L);
			return paginate(List.of(), page, size, summary, List.of(), List.of(), filter, now);
		}

		List<ContributionDTO> rows = new ArrayList<>();
		Map<String, UnitQuantityAccumulator> unitAcc = new LinkedHashMap<>();

		for (Allocation a : allocationRepo.findAllWithDetailsForReports()) {
			PartnerOrganization p = a.getOffer().getPartner();
			if (p == null || !p.getId().equals(org.getId())) {
				continue;
			}
			DispatchTask dt = a.getDispatchTask();
			DeliveryProof dp = dt != null ? dt.getDeliveryProof() : null;
			boolean isVerified = a.getStatus() == AllocationStatus.FULFILLED
				|| (dt != null && (dt.getStatus() == DispatchStatus.CONFIRMED
					|| (dp != null && dp.getVerificationStatus() == DeliveryVerificationStatus.VERIFIED)));
			if (!isVerified) {
				continue;
			}
			LocalDateTime confirmedAt = dp != null ? dp.getConfirmedAt() : a.getUpdatedAt();
			if (!ReportValidationSupport.withinRange(confirmedAt, filter)) {
				continue;
			}
			AidNeed need = a.getNeed();
			ResourceOffer offer = a.getOffer();
			if (!matchesTextAndCategory(need.getCategory(), need.getUnit(), need.getArea(), filter)) {
				continue;
			}

			BigDecimal qty = safeQty(a.getAllocatedQty());
			rows.add(new ContributionDTO(
				a.getId(),
				offer.getId(),
				need.getId(),
				dt != null ? dt.getId() : null,
				offer.getResourceName(),
				need.getCategory(),
				qty,
				need.getUnit(),
				need.getArea(),
				dt != null ? dt.getDeliveredAt() : null,
				confirmedAt,
				dp != null && dp.getVerificationMethod() != null ? dp.getVerificationMethod().name() : null
			));

			UnitQuantityAccumulator acc = unitAcc.computeIfAbsent(
				unitKey(need.getCategory(), need.getUnit()),
				k -> new UnitQuantityAccumulator(need.getCategory(), need.getUnit())
			);
			acc.addNeed(BigDecimal.ZERO, BigDecimal.ZERO, qty, BigDecimal.ZERO);
		}

		Comparator<ContributionDTO> comp = switch (sortSpec.field()) {
			case "deliveredAt" -> Comparator.comparing(ContributionDTO::getDeliveredAt, Comparator.nullsLast(Comparator.naturalOrder()));
			case "verifiedDeliveredQty" -> Comparator.comparing(ContributionDTO::getVerifiedDeliveredQty);
			case "area" -> Comparator.comparing(ContributionDTO::getArea, String.CASE_INSENSITIVE_ORDER);
			case "id" -> Comparator.comparing(ContributionDTO::getAllocationId);
			default -> Comparator.comparing(ContributionDTO::getConfirmedAt, Comparator.nullsLast(Comparator.naturalOrder()));
		};
		rows.sort(ReportValidationSupport.maybeReverse(comp, sortSpec.direction())
			.thenComparing(ContributionDTO::getAllocationId));

		Map<String, Object> summary = new LinkedHashMap<>();
		summary.put("organizationProfileExists", true);
		summary.put("organizationName", org.getName());
		summary.put("verificationStatus", org.getVerificationStatus().name());
		summary.put("verifiedDeliveryCount", rows.size());

		return paginate(rows, page, size, summary, List.of(), toUnitSummaries(unitAcc), filter, now);
	}

	@Override
	@Transactional(readOnly = true)
	public PagedReportResponseDTO<ResourceUtilizationDTO> getPartnerOwnResourcesReport(
			String partnerEmail,
			ReportFilterDTO rawFilter,
			int page,
			int size,
			String sort) {
		User user = loadPartnerUser(partnerEmail);
		ReportValidationSupport.validatePagination(page, size);
		ReportFilterDTO filter = ReportValidationSupport.normalizeAndPopulateBounds(
			rawFilter,
			"Own resource offers filtered by offer creation date (createdAt)"
		);
		filter.setPartnerId(null);
		ReportValidationSupport.SortSpec sortSpec = ReportValidationSupport.parseSort(
			sort, "createdAt", Sort.Direction.DESC, RESOURCE_SORTS
		);
		PartnerOrganization org = partnerRepo.findByUserId(user.getId()).orElse(null);
		if (org == null) {
			Map<String, Object> summary = new LinkedHashMap<>();
			summary.put("organizationProfileExists", false);
			summary.put("totalOffers", 0L);
			return paginate(List.of(), page, size, summary, List.of(), List.of(), filter, LocalDateTime.now());
		}
		return buildResourceUtilizationReport(org, filter, page, size, sortSpec);
	}

	private PagedReportResponseDTO<ResourceUtilizationDTO> buildResourceUtilizationReport(
			PartnerOrganization scopedOrg,
			ReportFilterDTO filter,
			int page,
			int size,
			ReportValidationSupport.SortSpec sortSpec) {
		LocalDateTime now = LocalDateTime.now();
		LocalDateTime expiringSoonCutoff = now.plusHours(48);
		OfferStatus statusFilter = ReportValidationSupport.parseOfferStatus(filter.getStatus());

		List<ResourceOffer> rawOffers = scopedOrg != null
			? resourceOfferRepo.findAllByPartnerIdOrderByCreatedAtDesc(scopedOrg.getId())
			: resourceOfferRepo.findAllWithPartnerForReports();

		List<ResourceOffer> offers = rawOffers.stream()
			.filter(o -> ReportValidationSupport.withinRange(o.getCreatedAt(), filter))
			.filter(o -> matchesOfferFilter(o, filter))
			.filter(o -> statusFilter == null || o.getStatus() == statusFilter)
			.toList();

		Map<Long, BigDecimal> reservedByOffer = toIdBigDecimalMap(allocationRepo.sumActiveReservedGroupedByAllOffers());
		Map<Long, BigDecimal> verifiedByOffer = toIdBigDecimalMap(allocationRepo.sumVerifiedDeliveredGroupedByAllOffers());

		long availableCount = 0;
		long scheduledCount = 0;
		long exhaustedCount = 0;
		long expiredCount = 0;
		long withdrawnCount = 0;
		long approachingExpiryCount = 0;

		Map<String, UnitQuantityAccumulator> unitAcc = new LinkedHashMap<>();
		List<ResourceUtilizationDTO> rows = new ArrayList<>(offers.size());

		for (ResourceOffer o : offers) {
			PartnerOrganization partner = scopedOrg != null ? scopedOrg : o.getPartner();
			BigDecimal offered = safeQty(o.getQuantity());
			BigDecimal reserved = safeQty(reservedByOffer.get(o.getId()));
			BigDecimal verified = safeQty(verifiedByOffer.get(o.getId()));
			BigDecimal uncommitted = computeRemaining(offered, reserved, verified);

			boolean timeExpired = o.getAvailableUntil() == null || !o.getAvailableUntil().isAfter(now);
			boolean isExpired = o.getStatus() == OfferStatus.EXPIRED || (timeExpired && o.getStatus() != OfferStatus.EXHAUSTED && o.getStatus() != OfferStatus.WITHDRAWN);
			boolean isWithdrawn = o.getStatus() == OfferStatus.WITHDRAWN;
			boolean isUpcoming = o.getAvailableFrom() != null && o.getAvailableFrom().isAfter(now);
			boolean partnerVerified = partner != null && partner.getVerificationStatus() == VerificationStatus.VERIFIED;

			BigDecimal currentlyAllocatable = BigDecimal.ZERO;
			boolean allocatable = false;
			boolean approachingExpiry = false;

			if (isWithdrawn) {
				withdrawnCount++;
			} else if (isExpired) {
				expiredCount++;
			} else if (o.getStatus() == OfferStatus.EXHAUSTED || uncommitted.compareTo(BigDecimal.ZERO) <= 0) {
				exhaustedCount++;
			} else if (isUpcoming) {
				scheduledCount++;
			} else if (partnerVerified) {
				availableCount++;
				currentlyAllocatable = uncommitted;
				allocatable = true;
				if (!o.getAvailableUntil().isAfter(expiringSoonCutoff)) {
					approachingExpiry = true;
					approachingExpiryCount++;
				}
			}

			BigDecimal resUtilPct = computeRatioPct(reserved, offered);
			BigDecimal verUtilPct = computeRatioPct(verified, offered);
			BigDecimal totalUtilPct = computeRatioPct(reserved.add(verified), offered);

			rows.add(new ResourceUtilizationDTO(
				o.getId(),
				partner != null ? partner.getId() : null,
				partner != null ? partner.getName() : null,
				o.getResourceName(),
				o.getCategory(),
				o.getArea(),
				o.getUnit(),
				offered,
				reserved,
				verified,
				uncommitted,
				currentlyAllocatable,
				o.getAvailableFrom(),
				o.getAvailableUntil(),
				o.getStatus(),
				allocatable,
				isExpired,
				approachingExpiry,
				resUtilPct,
				verUtilPct,
				totalUtilPct,
				o.getCreatedAt()
			));

			UnitQuantityAccumulator acc = unitAcc.computeIfAbsent(
				unitKey(o.getCategory(), o.getUnit()),
				k -> new UnitQuantityAccumulator(o.getCategory(), o.getUnit())
			);
			acc.addOffer(offered, reserved, verified, uncommitted);
		}

		Comparator<ResourceUtilizationDTO> comp = switch (sortSpec.field()) {
			case "availableUntil" -> Comparator.comparing(ResourceUtilizationDTO::getAvailableUntil, Comparator.nullsLast(Comparator.naturalOrder()));
			case "offeredQuantity" -> Comparator.comparing(ResourceUtilizationDTO::getOriginalOfferedQuantity);
			case "verifiedUtilizationPercentage" -> Comparator.comparing(ResourceUtilizationDTO::getVerifiedUtilizationPercentage);
			case "reservationUtilizationPercentage" -> Comparator.comparing(ResourceUtilizationDTO::getReservationUtilizationPercentage);
			case "id" -> Comparator.comparing(ResourceUtilizationDTO::getOfferId);
			default -> Comparator.comparing(ResourceUtilizationDTO::getCreatedAt, Comparator.nullsLast(Comparator.naturalOrder()));
		};
		rows.sort(ReportValidationSupport.maybeReverse(comp, sortSpec.direction())
			.thenComparing(ResourceUtilizationDTO::getOfferId));

		Map<String, Object> summary = new LinkedHashMap<>();
		if (scopedOrg != null) {
			summary.put("organizationProfileExists", true);
			summary.put("organizationName", scopedOrg.getName());
			summary.put("verificationStatus", scopedOrg.getVerificationStatus().name());
		}
		summary.put("totalOffers", offers.size());
		summary.put("availableOffers", availableCount);
		summary.put("scheduledOffers", scheduledCount);
		summary.put("exhaustedOffers", exhaustedCount);
		summary.put("expiredOffers", expiredCount);
		summary.put("withdrawnOffers", withdrawnCount);
		summary.put("approachingExpiryOffers", approachingExpiryCount);

		List<StatusCountDTO> dist = List.of(
			new StatusCountDTO("AVAILABLE", "Available", availableCount),
			new StatusCountDTO("SCHEDULED", "Scheduled", scheduledCount),
			new StatusCountDTO("EXHAUSTED", "Exhausted", exhaustedCount),
			new StatusCountDTO("EXPIRED", "Expired", expiredCount),
			new StatusCountDTO("WITHDRAWN", "Withdrawn", withdrawnCount)
		);

		return paginate(rows, page, size, summary, dist, toUnitSummaries(unitAcc), filter, now);
	}

	private ImpactReportDTO.SdgSection buildSdgSection(
			String sdgCode,
			String sdgTitle,
			String description,
			List<AidNeed> allEligibleNeeds,
			List<DispatchTask> verifiedDispatches,
			Map<Long, BigDecimal> verifiedByNeed,
			Set<String> categoryFilter) {
		List<AidNeed> matchingNeeds = categoryFilter == null
			? allEligibleNeeds
			: allEligibleNeeds.stream()
				.filter(n -> categoryFilter.contains(n.getCategory().toUpperCase(Locale.ROOT)))
				.toList();

		List<DispatchTask> matchingDispatches = categoryFilter == null
			? verifiedDispatches
			: verifiedDispatches.stream()
				.filter(d -> categoryFilter.contains(d.getAllocation().getNeed().getCategory().toUpperCase(Locale.ROOT)))
				.toList();

		long fulfilledCount = 0;
		BigDecimal ratioSum = BigDecimal.ZERO;
		for (AidNeed n : matchingNeeds) {
			BigDecimal req = safeQty(n.getQuantity());
			BigDecimal ver = safeQty(verifiedByNeed.get(n.getId()));
			if (ver.compareTo(req) > 0) {
				ver = req;
			}
			if (n.getStatus() == NeedStatus.FULFILLED || ver.compareTo(req) >= 0) {
				fulfilledCount++;
			}
			if (req.compareTo(BigDecimal.ZERO) > 0) {
				ratioSum = ratioSum.add(ver.divide(req, 6, RoundingMode.HALF_UP));
			}
		}

		BigDecimal avgPct = matchingNeeds.isEmpty()
			? null
			: ratioSum.multiply(HUNDRED).divide(BigDecimal.valueOf(matchingNeeds.size()), 2, RoundingMode.HALF_UP);

		Map<String, UnitQuantityAccumulator> unitAcc = new LinkedHashMap<>();
		for (DispatchTask d : matchingDispatches) {
			Allocation alloc = d.getAllocation();
			AidNeed need = alloc.getNeed();
			UnitQuantityAccumulator acc = unitAcc.computeIfAbsent(
				unitKey(need.getCategory(), need.getUnit()),
				k -> new UnitQuantityAccumulator(need.getCategory(), need.getUnit())
			);
			acc.addNeed(BigDecimal.ZERO, BigDecimal.ZERO, safeQty(alloc.getAllocatedQty()), BigDecimal.ZERO);
		}

		return new ImpactReportDTO.SdgSection(
			sdgCode,
			sdgTitle,
			description,
			matchingNeeds.size(),
			fulfilledCount,
			matchingDispatches.size(),
			avgPct,
			toUnitSummaries(unitAcc)
		);
	}

	private NeedCohortStats computeNeedCohortStats(
			List<AidNeed> needs,
			Map<Long, BigDecimal> verifiedByNeed,
			LocalDateTime now) {
		NeedCohortStats stats = new NeedCohortStats();
		stats.totalCount = needs.size();
		BigDecimal sumRatios = BigDecimal.ZERO;

		for (AidNeed n : needs) {
			NeedStatus st = n.getStatus();
			if (st == NeedStatus.PENDING) {
				stats.pendingCount++;
			} else if (st == NeedStatus.REJECTED) {
				stats.rejectedCount++;
			} else if (st == NeedStatus.CANCELLED) {
				stats.cancelledCount++;
			} else if (st == NeedStatus.EXPIRED) {
				stats.expiredCount++;
			}

			if (EXCLUDED_FULFILMENT_STATUSES.contains(st)) {
				continue;
			}

			BigDecimal req = safeQty(n.getQuantity());
			BigDecimal ver = safeQty(verifiedByNeed.get(n.getId()));
			if (ver.compareTo(req) > 0) {
				ver = req;
			}

			boolean fulfilled = st == NeedStatus.FULFILLED || (req.compareTo(BigDecimal.ZERO) > 0 && ver.compareTo(req) >= 0);
			boolean partial = !fulfilled && ver.compareTo(BigDecimal.ZERO) > 0;
			boolean unexpired = n.getValidUntil() == null || n.getValidUntil().isAfter(now);

			stats.eligibleCount++;
			if (fulfilled) {
				stats.fullyFulfilledCount++;
			} else if (partial) {
				stats.partiallyFulfilledCount++;
			}
			if (ACTIVE_OPEN_NEED_STATUSES.contains(st) && unexpired && !fulfilled) {
				stats.activeOpenCount++;
			}
			if (req.compareTo(BigDecimal.ZERO) > 0) {
				sumRatios = sumRatios.add(ver.divide(req, 6, RoundingMode.HALF_UP));
			}
		}

		stats.averageFulfilmentPct = stats.eligibleCount == 0
			? null
			: sumRatios.multiply(HUNDRED).divide(BigDecimal.valueOf(stats.eligibleCount), 2, RoundingMode.HALF_UP);
		stats.fullyFulfilledRate = stats.eligibleCount == 0
			? null
			: BigDecimal.valueOf(stats.fullyFulfilledCount)
				.multiply(HUNDRED)
				.divide(BigDecimal.valueOf(stats.eligibleCount), 2, RoundingMode.HALF_UP);

		return stats;
	}

	private void incrementBucket(
			List<TrendReportDTO.TrendPoint> buckets,
			LocalDateTime ts,
			java.util.function.Consumer<TrendReportDTO.TrendPoint> updater) {
		if (ts == null) {
			return;
		}
		LocalDate d = ts.toLocalDate();
		for (TrendReportDTO.TrendPoint p : buckets) {
			if (!d.isBefore(p.getPeriodStart()) && !d.isAfter(p.getPeriodEnd())) {
				updater.accept(p);
				return;
			}
		}
	}

	private void validateReferencedActors(ReportFilterDTO filter) {
		if (filter.getPartnerId() != null && !partnerRepo.existsById(filter.getPartnerId())) {
			throw new ResourceNotFoundException("Partner organization not found with id: " + filter.getPartnerId());
		}
		if (filter.getVolunteerId() != null) {
			User v = userRepo.findById(filter.getVolunteerId())
				.orElseThrow(() -> new ResourceNotFoundException("Volunteer user not found with id: " + filter.getVolunteerId()));
			if (v.getRole() != Role.VOLUNTEER) {
				throw new BadRequestException("Referenced user #" + filter.getVolunteerId() + " does not have the VOLUNTEER role.");
			}
		}
	}

	private boolean matchesOfferFilter(ResourceOffer o, ReportFilterDTO filter) {
		if (!matchesTextAndCategory(o.getCategory(), o.getUnit(), o.getArea(), filter)) {
			return false;
		}
		return filter.getPartnerId() == null || (o.getPartner() != null && o.getPartner().getId().equals(filter.getPartnerId()));
	}

	private boolean matchesAllocationFilter(Allocation a, ReportFilterDTO filter) {
		AidNeed need = a.getNeed();
		ResourceOffer offer = a.getOffer();
		PartnerOrganization partner = offer.getPartner();
		if (!matchesTextAndCategory(need.getCategory(), need.getUnit(), need.getArea(), filter)) {
			return false;
		}
		if (filter.getPartnerId() != null && (partner == null || !partner.getId().equals(filter.getPartnerId()))) {
			return false;
		}
		if (filter.getVerificationStatus() != null) {
			DeliveryProof dp = a.getDispatchTask() != null ? a.getDispatchTask().getDeliveryProof() : null;
			return dp != null && dp.getVerificationStatus() != null
				&& dp.getVerificationStatus().name().equals(filter.getVerificationStatus());
		}
		return true;
	}

	private boolean matchesDispatchScopeFilter(DispatchTask d, ReportFilterDTO filter) {
		Allocation a = d.getAllocation();
		AidNeed need = a.getNeed();
		ResourceOffer offer = a.getOffer();
		PartnerOrganization partner = offer.getPartner();
		if (!matchesTextAndCategory(need.getCategory(), need.getUnit(), need.getArea(), filter)) {
			return false;
		}
		if (filter.getPartnerId() != null && (partner == null || !partner.getId().equals(filter.getPartnerId()))) {
			return false;
		}
		return filter.getVolunteerId() == null || (d.getVolunteer() != null && d.getVolunteer().getId().equals(filter.getVolunteerId()));
	}

	private boolean matchesTextAndCategory(String category, String unit, String area, ReportFilterDTO filter) {
		if (filter.getCategory() != null && !filter.getCategory().equalsIgnoreCase(category)) {
			return false;
		}
		if (filter.getUnit() != null && !filter.getUnit().equalsIgnoreCase(unit)) {
			return false;
		}
		if (!matchesAssignedScope(area, filter)) {
			return false;
		}
		return matchesArea(area, filter.getArea());
	}

	private boolean matchesAssignedScope(String actualArea, ReportFilterDTO filter) {
		List<String> scopeKeys = filter != null ? filter.getScopedAreaKeys() : null;
		if (scopeKeys == null) {
			return true;
		}
		if (scopeKeys.isEmpty() || actualArea == null) {
			return false;
		}
		String actualKey = com.relieflink.models.CoordinatorAreaSupport.normalizeKey(actualArea);
		return scopeKeys.contains(actualKey);
	}

	private boolean matchesArea(String actualArea, String filterArea) {
		if (filterArea == null || filterArea.isBlank()) {
			return true;
		}
		return actualArea != null
			&& actualArea.toLowerCase(Locale.ROOT).contains(filterArea.toLowerCase(Locale.ROOT));
	}

	private boolean isCurrentlyAllocatable(ResourceOffer o, BigDecimal remaining, LocalDateTime now) {
		return o.getPartner() != null
			&& o.getPartner().getVerificationStatus() == VerificationStatus.VERIFIED
			&& (o.getStatus() == OfferStatus.AVAILABLE || o.getStatus() == OfferStatus.PARTIALLY_ALLOCATED || o.getStatus() == OfferStatus.ALLOCATED)
			&& (o.getAvailableFrom() == null || !o.getAvailableFrom().isAfter(now))
			&& (o.getAvailableUntil() != null && o.getAvailableUntil().isAfter(now))
			&& remaining.compareTo(BigDecimal.ZERO) > 0;
	}

	private BigDecimal computeCompatiblePartnerUtilization(List<ResourceOffer> offers, Map<Long, BigDecimal> verifiedByOffer) {
		if (offers.isEmpty()) {
			return null;
		}
		Set<String> units = new HashSet<>();
		BigDecimal totalOffered = BigDecimal.ZERO;
		BigDecimal totalVerified = BigDecimal.ZERO;
		BigDecimal ratioSum = BigDecimal.ZERO;
		long validOffers = 0;

		for (ResourceOffer o : offers) {
			BigDecimal off = safeQty(o.getQuantity());
			BigDecimal ver = safeQty(verifiedByOffer.get(o.getId()));
			if (o.getUnit() != null) {
				units.add(o.getUnit().toUpperCase(Locale.ROOT));
			}
			totalOffered = totalOffered.add(off);
			totalVerified = totalVerified.add(ver);
			if (off.compareTo(BigDecimal.ZERO) > 0) {
				ratioSum = ratioSum.add(ver.divide(off, 6, RoundingMode.HALF_UP));
				validOffers++;
			}
		}
		if (units.size() == 1 && totalOffered.compareTo(BigDecimal.ZERO) > 0) {
			return totalVerified.multiply(HUNDRED).divide(totalOffered, 2, RoundingMode.HALF_UP);
		}
		return validOffers == 0
			? null
			: ratioSum.multiply(HUNDRED).divide(BigDecimal.valueOf(validOffers), 2, RoundingMode.HALF_UP);
	}

	private <T> PagedReportResponseDTO<T> paginate(
			List<T> allRows,
			int page,
			int size,
			Map<String, Object> summary,
			List<StatusCountDTO> distributions,
			List<UnitQuantitySummaryDTO> unitSummaries,
			ReportFilterDTO appliedFilters,
			LocalDateTime generatedAt) {
		long total = allRows.size();
		int totalPages = total == 0 ? 0 : (int) Math.ceil((double) total / size);
		int start = Math.min(page * size, allRows.size());
		int end = Math.min(start + size, allRows.size());
		List<T> slice = allRows.subList(start, end);

		return new PagedReportResponseDTO<>(
			new ArrayList<>(slice),
			page,
			size,
			total,
			totalPages,
			page == 0,
			totalPages == 0 || page + 1 >= totalPages,
			summary,
			distributions,
			unitSummaries,
			appliedFilters,
			generatedAt
		);
	}

	private List<UnitQuantitySummaryDTO> toUnitSummaries(Map<String, UnitQuantityAccumulator> accMap) {
		return accMap.values().stream()
			.map(UnitQuantityAccumulator::toDto)
			.toList();
	}

	private String unitKey(String category, String unit) {
		return (category != null ? category.toUpperCase(Locale.ROOT) : "OTHER")
			+ "|"
			+ (unit != null ? unit.toUpperCase(Locale.ROOT) : "UNIT");
	}

	private BigDecimal computeRemaining(BigDecimal offered, BigDecimal reserved, BigDecimal verified) {
		BigDecimal rem = safeQty(offered).subtract(safeQty(reserved)).subtract(safeQty(verified));
		return rem.compareTo(BigDecimal.ZERO) < 0 ? BigDecimal.ZERO : rem;
	}

	private BigDecimal computeRatioPct(BigDecimal num, BigDecimal denom) {
		if (denom == null || denom.compareTo(BigDecimal.ZERO) <= 0) {
			return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
		}
		return safeQty(num).multiply(HUNDRED).divide(denom, 2, RoundingMode.HALF_UP);
	}

	private BigDecimal safeQty(BigDecimal value) {
		return value != null ? value : BigDecimal.ZERO;
	}

	private LocalDateTime coalesceTs(LocalDateTime a, LocalDateTime b) {
		return a != null ? a : b;
	}

	private String normalizeKey(String value) {
		return value == null ? "unspecified" : value.trim().toLowerCase(Locale.ROOT);
	}

	private int urgencyWeight(UrgencyLevel urgency) {
		if (urgency == null) {
			return 0;
		}
		return switch (urgency) {
			case CRITICAL -> 4;
			case HIGH -> 3;
			case MEDIUM -> 2;
			case LOW -> 1;
		};
	}

	private Map<Long, BigDecimal> toIdBigDecimalMap(List<Object[]> rows) {
		Map<Long, BigDecimal> map = new HashMap<>();
		for (Object[] r : rows) {
			if (r[0] != null && r[1] != null) {
				map.put((Long) r[0], (BigDecimal) r[1]);
			}
		}
		return map;
	}

	private Map<Long, LocalDateTime> toIdDateTimeMap(List<Object[]> rows) {
		Map<Long, LocalDateTime> map = new HashMap<>();
		for (Object[] r : rows) {
			if (r[0] != null && r[1] != null) {
				map.put((Long) r[0], (LocalDateTime) r[1]);
			}
		}
		return map;
	}

	private User authorizeReportActor(String email, ReportFilterDTO filter) {
		User user = userRepo.findByEmail(DispatchSupport.normalizeEmail(email))
			.orElseThrow(() -> new ResourceNotFoundException("Authenticated user not found."));
		if (user.getRole() == Role.ADMIN) {
			filter.setScopedAreaKeys(null);
			return user;
		}
		if (user.getRole() == Role.COORDINATOR) {
			List<String> keys = com.relieflink.models.CoordinatorAreaSupport.normalizedAreaKeys(user);
			if (filter.getArea() != null && !filter.getArea().isBlank()) {
				String reqKey = com.relieflink.models.CoordinatorAreaSupport.normalizeKey(filter.getArea());
				boolean matchesAssigned = keys.stream().anyMatch(k -> k.equals(reqKey) || k.contains(reqKey));
				if (!matchesAssigned) {
					throw new AccessDeniedException(
						"Area filter '" + filter.getArea() + "' is outside your assigned service areas."
					);
				}
			}
			filter.setScopedAreaKeys(keys);
			return user;
		}
		throw new AccessDeniedException("Only administrators and field coordinators can access analytical reports.");
	}

	private User loadPartnerUser(String email) {
		User user = userRepo.findByEmail(DispatchSupport.normalizeEmail(email))
			.orElseThrow(() -> new ResourceNotFoundException("Authenticated partner user not found."));
		if (user.getRole() != Role.PARTNER) {
			throw new AccessDeniedException("Only partner users can access organization contribution reports.");
		}
		return user;
	}

	private static final class NeedCohortStats {
		long totalCount;
		long pendingCount;
		long activeOpenCount;
		long partiallyFulfilledCount;
		long fullyFulfilledCount;
		long expiredCount;
		long rejectedCount;
		long cancelledCount;
		long eligibleCount;
		BigDecimal averageFulfilmentPct;
		BigDecimal fullyFulfilledRate;
	}

	private static final class UnitQuantityAccumulator {
		private final String category;
		private final String unit;
		private BigDecimal required = BigDecimal.ZERO;
		private BigDecimal offered = BigDecimal.ZERO;
		private BigDecimal reserved = BigDecimal.ZERO;
		private BigDecimal verified = BigDecimal.ZERO;
		private BigDecimal remaining = BigDecimal.ZERO;
		private boolean hasNeedFields;
		private boolean hasOfferFields;

		private UnitQuantityAccumulator(String category, String unit) {
			this.category = category;
			this.unit = unit;
		}

		private void addNeed(BigDecimal req, BigDecimal res, BigDecimal ver, BigDecimal rem) {
			this.hasNeedFields = true;
			this.required = this.required.add(req);
			this.reserved = this.reserved.add(res);
			this.verified = this.verified.add(ver);
			this.remaining = this.remaining.add(rem);
		}

		private void addOffer(BigDecimal off, BigDecimal res, BigDecimal ver, BigDecimal rem) {
			this.hasOfferFields = true;
			this.offered = this.offered.add(off);
			this.reserved = this.reserved.add(res);
			this.verified = this.verified.add(ver);
			this.remaining = this.remaining.add(rem);
		}

		private void addAllocation(BigDecimal res, BigDecimal ver) {
			this.reserved = this.reserved.add(res);
			this.verified = this.verified.add(ver);
		}

		private UnitQuantitySummaryDTO toDto() {
			return new UnitQuantitySummaryDTO(
				category,
				unit,
				hasNeedFields ? required : null,
				hasOfferFields ? offered : null,
				reserved,
				verified,
				(hasNeedFields || hasOfferFields) ? remaining : null
			);
		}
	}
}
