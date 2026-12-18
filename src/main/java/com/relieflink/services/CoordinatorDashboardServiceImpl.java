package com.relieflink.services;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.relieflink.dto.AreaFulfilmentDTO;
import com.relieflink.dto.CategoryFulfilmentDTO;
import com.relieflink.dto.CoordinatorDashboardDTO;
import com.relieflink.dto.DashboardActivityDTO;
import com.relieflink.dto.DashboardAttentionDTO;
import com.relieflink.dto.DispatchResponse;
import com.relieflink.dto.NeedDTO;
import com.relieflink.dto.StatusCountDTO;
import com.relieflink.exceptions.ResourceNotFoundException;
import com.relieflink.models.AidNeed;
import com.relieflink.models.AllocationStatus;
import com.relieflink.models.AuditEvent;
import com.relieflink.models.DeliveryVerificationStatus;
import com.relieflink.models.DispatchStatus;
import com.relieflink.models.DispatchTask;
import com.relieflink.models.NeedStatus;
import com.relieflink.models.OfferStatus;
import com.relieflink.models.ResourceCategory;
import com.relieflink.models.Role;
import com.relieflink.models.UrgencyLevel;
import com.relieflink.models.User;
import com.relieflink.models.VerificationStatus;
import com.relieflink.repos.AidNeedRepo;
import com.relieflink.repos.AllocationRepo;
import com.relieflink.repos.AuditEventRepo;
import com.relieflink.repos.DispatchTaskRepo;
import com.relieflink.repos.PartnerRepo;
import com.relieflink.repos.ResourceOfferRepo;
import com.relieflink.repos.UserRepo;

@Service
public class CoordinatorDashboardServiceImpl implements CoordinatorDashboardService {

	private static final BigDecimal HUNDRED = new BigDecimal("100");
	private static final List<NeedStatus> ACTIVE_OPEN_NEED_STATUSES = List.of(
		NeedStatus.OPEN,
		NeedStatus.PARTIALLY_FULFILLED,
		NeedStatus.PARTIALLY_ALLOCATED,
		NeedStatus.ALLOCATED
	);
	private static final List<NeedStatus> EXCLUDED_FROM_FULFILMENT_DENOMINATOR = List.of(
		NeedStatus.PENDING,
		NeedStatus.REJECTED,
		NeedStatus.CANCELLED
	);
	private static final int PREVIEW_LIMIT = 5;
	private static final int AREA_LIMIT = 10;
	private static final int ACTIVITY_LIMIT = 8;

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
	public CoordinatorDashboardDTO getDashboard(String coordinatorEmail) {
		loadCoordinator(coordinatorEmail);
		LocalDateTime now = LocalDateTime.now();
		LocalDateTime expiringSoonCutoff = now.plusHours(48);

		CoordinatorDashboardDTO dto = new CoordinatorDashboardDTO();
		dto.setGeneratedAt(now);

		// 1. Need lifecycle counts & fulfilment metrics
		NeedMetrics needMetrics = computeNeedMetrics(now, expiringSoonCutoff);
		dto.setTotalNeeds(needMetrics.totalNeeds);
		dto.setPendingNeeds(needMetrics.pendingCount);
		dto.setOpenNeeds(needMetrics.activeOpenNeedsCount);
		dto.setPartiallyFulfilledNeeds(needMetrics.partiallyFulfilledStatusCount);
		dto.setFulfilledNeeds(needMetrics.fulfilledStatusCount);
		dto.setExpiredNeeds(needMetrics.expiredStatusCount);
		dto.setRejectedNeeds(needMetrics.rejectedStatusCount);
		dto.setCancelledNeeds(needMetrics.cancelledStatusCount);
		dto.setTotalEligibleVerifiedNeeds(needMetrics.eligibleVerifiedCount);
		dto.setAverageVerifiedFulfilmentPercentage(needMetrics.averageVerifiedFulfilmentPct);
		dto.setFullyFulfilledNeedRate(needMetrics.fullyFulfilledNeedRate);
		dto.setNeedStatusDistribution(needMetrics.needStatusDistribution);
		dto.setCategoryFulfilment(needMetrics.categoryFulfilment);
		dto.setAreaFulfilment(needMetrics.areaFulfilment);

		// 2. Resource Offer metrics (respecting partner verification, availability window, remaining qty)
		OfferMetrics offerMetrics = computeOfferMetrics(now, expiringSoonCutoff);
		dto.setTotalOffers(offerMetrics.totalOffers);
		dto.setAvailableOffers(offerMetrics.availableOffers);
		dto.setScheduledOffers(offerMetrics.scheduledOffers);
		dto.setExhaustedOffers(offerMetrics.exhaustedOffers);
		dto.setExpiredOffers(offerMetrics.expiredOffers);
		dto.setWithdrawnOffers(offerMetrics.withdrawnOffers);

		// 3. Allocation metrics
		Map<AllocationStatus, Long> allocCounts = toEnumCountMap(allocationRepo.countGroupedByStatus(), AllocationStatus.class);
		long reservedAlloc = allocCounts.getOrDefault(AllocationStatus.RESERVED, 0L)
			+ allocCounts.getOrDefault(AllocationStatus.PROPOSED, 0L)
			+ allocCounts.getOrDefault(AllocationStatus.CONFIRMED, 0L);
		long dispatchedAlloc = allocCounts.getOrDefault(AllocationStatus.DISPATCHED, 0L)
			+ allocCounts.getOrDefault(AllocationStatus.DELIVERED, 0L);
		long fulfilledAlloc = allocCounts.getOrDefault(AllocationStatus.FULFILLED, 0L);
		long cancelledAlloc = allocCounts.getOrDefault(AllocationStatus.CANCELLED, 0L);
		long totalAlloc = reservedAlloc + dispatchedAlloc + fulfilledAlloc + cancelledAlloc;
		dto.setTotalAllocations(totalAlloc);
		dto.setReservedAllocations(reservedAlloc);
		dto.setDispatchedAllocations(dispatchedAlloc);
		dto.setActiveAllocations(reservedAlloc + dispatchedAlloc);
		dto.setFulfilledAllocations(fulfilledAlloc);
		dto.setCancelledAllocations(cancelledAlloc);

		// 4. Partner organization metrics
		Map<VerificationStatus, Long> partnerCounts = toEnumCountMap(partnerRepo.countGroupedByVerificationStatus(), VerificationStatus.class);
		long pendingPartners = partnerCounts.getOrDefault(VerificationStatus.PENDING, 0L);
		long verifiedPartners = partnerCounts.getOrDefault(VerificationStatus.VERIFIED, 0L);
		long rejectedPartners = partnerCounts.getOrDefault(VerificationStatus.REJECTED, 0L);
		dto.setTotalPartners(pendingPartners + verifiedPartners + rejectedPartners);
		dto.setVerifiedPartners(verifiedPartners);
		dto.setPendingPartners(pendingPartners);
		dto.setRejectedPartners(rejectedPartners);

		// 5. Volunteer & Dispatch metrics
		dto.setTotalVolunteers(userRepo.countByRole(Role.VOLUNTEER));
		dto.setActiveVolunteers(dispatchTaskRepo.countDistinctVolunteersByStatusIn(DispatchSupport.ACTIVE_DISPATCH_STATUSES));
		dto.setAcceptedVolunteerCount(dispatchTaskRepo.countDistinctVolunteersByStatusIn(List.of(DispatchStatus.ACCEPTED)));
		dto.setInProgressVolunteerCount(dispatchTaskRepo.countDistinctVolunteersByStatusIn(
			List.of(DispatchStatus.ACCEPTED, DispatchStatus.PICKED_UP)
		));

		Map<DispatchStatus, Long> dispatchCounts = toEnumCountMap(dispatchTaskRepo.countGroupedByStatus(), DispatchStatus.class);
		long assignedTasks = dispatchCounts.getOrDefault(DispatchStatus.ASSIGNED, 0L)
			+ dispatchCounts.getOrDefault(DispatchStatus.PENDING, 0L);
		long acceptedTasks = dispatchCounts.getOrDefault(DispatchStatus.ACCEPTED, 0L);
		long pickedUpTasks = dispatchCounts.getOrDefault(DispatchStatus.PICKED_UP, 0L);
		long deliveredTasks = dispatchCounts.getOrDefault(DispatchStatus.DELIVERED, 0L);
		long confirmedTasks = dispatchCounts.getOrDefault(DispatchStatus.CONFIRMED, 0L);
		long declinedTasks = dispatchCounts.getOrDefault(DispatchStatus.DECLINED, 0L);
		long cancelledTasks = dispatchCounts.getOrDefault(DispatchStatus.CANCELLED, 0L);
		long overdueTasks = dispatchTaskRepo.countOverdueTasks(DispatchSupport.ACTIVE_DISPATCH_STATUSES, now);

		dto.setAssignedTasks(assignedTasks);
		dto.setAcceptedTasks(acceptedTasks);
		dto.setPickedUpTasks(pickedUpTasks);
		dto.setDeliveredUnverifiedTasks(deliveredTasks);
		dto.setConfirmedTasks(confirmedTasks);
		dto.setDeclinedTasks(declinedTasks);
		dto.setCancelledTasks(cancelledTasks);
		dto.setOverdueTasks(overdueTasks);

		// 6. Distinct Delivery Verification counts
		VerificationMetrics verifMetrics = computeVerificationMetrics();
		dto.setPendingDeliveryVerification(verifMetrics.pendingVerification);
		dto.setAwaitingAcknowledgementDeliveries(verifMetrics.awaitingAck);
		dto.setUnderReviewDeliveries(verifMetrics.underReview);
		dto.setRejectedDeliveryEvidence(verifMetrics.rejectedEvidence);
		dto.setUnresolvedDeliveryDiscrepancies(verifMetrics.unresolvedDiscrepancies);
		dto.setVerifiedDeliveries(verifMetrics.verifiedDeliveries);

		// 7. Limited operational previews (max 5 each)
		List<NeedDTO> urgentNeeds = aidNeedRepo.findTopUrgentActiveNeeds(
				ACTIVE_OPEN_NEED_STATUSES,
				now,
				PageRequest.of(0, PREVIEW_LIMIT)
			).stream()
			.map(NeedValidationSupport::toNeedDTO)
			.toList();
		dto.setUrgentNeeds(urgentNeeds);

		List<DispatchResponse> overduePreviews = dispatchTaskRepo.findTopOverdueTasks(
				DispatchSupport.ACTIVE_DISPATCH_STATUSES,
				now,
				PageRequest.of(0, PREVIEW_LIMIT)
			).stream()
			.map(task -> DispatchSupport.toResponse(task, now))
			.toList();
		dto.setRecentOverdueTasks(overduePreviews);

		List<DispatchResponse> pendingDeliveryPreviews = dispatchTaskRepo.findTopPendingVerificationDeliveries(
				PageRequest.of(0, PREVIEW_LIMIT)
			).stream()
			.map(task -> DispatchSupport.toResponse(task, now))
			.toList();
		dto.setRecentPendingDeliveries(pendingDeliveryPreviews);

		// 8. Attention panel & recent audit events
		dto.setAttentionItems(buildAttentionItems(
			pendingPartners,
			needMetrics,
			offerMetrics,
			overdueTasks,
			declinedTasks,
			verifMetrics
		));

		List<DashboardActivityDTO> recentActivities = auditEventRepo.findRecentWithActor(PageRequest.of(0, ACTIVITY_LIMIT))
			.stream()
			.map(this::toActivityDTO)
			.toList();
		dto.setRecentActivities(recentActivities);

		return dto;
	}

	private NeedMetrics computeNeedMetrics(LocalDateTime now, LocalDateTime expiringSoonCutoff) {
		Map<NeedStatus, Long> statusCounts = toEnumCountMap(aidNeedRepo.countGroupedByStatus(), NeedStatus.class);
		long pending = statusCounts.getOrDefault(NeedStatus.PENDING, 0L);
		long openStatus = statusCounts.getOrDefault(NeedStatus.OPEN, 0L)
			+ statusCounts.getOrDefault(NeedStatus.PARTIALLY_ALLOCATED, 0L)
			+ statusCounts.getOrDefault(NeedStatus.ALLOCATED, 0L);
		long partiallyFulfilledStatus = statusCounts.getOrDefault(NeedStatus.PARTIALLY_FULFILLED, 0L);
		long fulfilledStatus = statusCounts.getOrDefault(NeedStatus.FULFILLED, 0L);
		long expiredStatus = statusCounts.getOrDefault(NeedStatus.EXPIRED, 0L);
		long rejectedStatus = statusCounts.getOrDefault(NeedStatus.REJECTED, 0L);
		long cancelledStatus = statusCounts.getOrDefault(NeedStatus.CANCELLED, 0L);
		long totalNeeds = pending + openStatus + partiallyFulfilledStatus + fulfilledStatus + expiredStatus + rejectedStatus + cancelledStatus;

		List<StatusCountDTO> distribution = List.of(
			new StatusCountDTO(NeedStatus.PENDING.name(), "Pending", pending),
			new StatusCountDTO(NeedStatus.OPEN.name(), "Open", openStatus),
			new StatusCountDTO(NeedStatus.PARTIALLY_FULFILLED.name(), "Partially Fulfilled", partiallyFulfilledStatus),
			new StatusCountDTO(NeedStatus.FULFILLED.name(), "Fulfilled", fulfilledStatus),
			new StatusCountDTO(NeedStatus.EXPIRED.name(), "Expired", expiredStatus),
			new StatusCountDTO(NeedStatus.REJECTED.name(), "Rejected", rejectedStatus),
			new StatusCountDTO(NeedStatus.CANCELLED.name(), "Cancelled", cancelledStatus)
		);

		Map<Long, BigDecimal> verifiedByNeed = toIdBigDecimalMap(allocationRepo.sumVerifiedDeliveredGroupedByNeedId());
		List<Object[]> projections = aidNeedRepo.findDashboardFulfilmentProjections(EXCLUDED_FROM_FULFILMENT_DENOMINATOR);

		long activeOpenNeedsCount = 0;
		long urgentOpenNeedsCount = 0;
		long approachingExpiryNeedsCount = 0;

		long eligibleCount = 0;
		long fullyFulfilledEligibleCount = 0;
		BigDecimal sumOfRatios = BigDecimal.ZERO;

		Map<String, GroupAccumulator> categoryAccumulators = new LinkedHashMap<>();
		for (ResourceCategory cat : ResourceCategory.values()) {
			categoryAccumulators.put(cat.name(), new GroupAccumulator(cat.name()));
		}
		Map<String, GroupAccumulator> areaAccumulators = new HashMap<>();

		for (Object[] row : projections) {
			Long needId = (Long) row[0];
			String category = row[1] != null ? ((String) row[1]).toUpperCase(Locale.ROOT) : ResourceCategory.OTHER.name();
			String rawArea = row[2] != null ? ((String) row[2]).trim() : "Unspecified";
			BigDecimal requiredQty = row[3] != null ? (BigDecimal) row[3] : BigDecimal.ZERO;
			NeedStatus status = (NeedStatus) row[4];
			LocalDateTime validUntil = (LocalDateTime) row[5];
			UrgencyLevel urgency = (UrgencyLevel) row[6];

			if (requiredQty.compareTo(BigDecimal.ZERO) <= 0) {
				continue;
			}

			BigDecimal verifiedQty = verifiedByNeed.getOrDefault(needId, BigDecimal.ZERO);
			if (verifiedQty.compareTo(BigDecimal.ZERO) < 0) {
				verifiedQty = BigDecimal.ZERO;
			}
			if (verifiedQty.compareTo(requiredQty) > 0) {
				verifiedQty = requiredQty;
			}

			boolean isFulfilled = status == NeedStatus.FULFILLED || verifiedQty.compareTo(requiredQty) >= 0;
			boolean isPartiallyFulfilled = !isFulfilled && verifiedQty.compareTo(BigDecimal.ZERO) > 0;
			boolean isActiveOpenStatus = ACTIVE_OPEN_NEED_STATUSES.contains(status);
			boolean isUnexpired = validUntil == null || validUntil.isAfter(now);

			if (isActiveOpenStatus && isUnexpired && !isFulfilled) {
				activeOpenNeedsCount++;
				if (urgency == UrgencyLevel.CRITICAL || urgency == UrgencyLevel.HIGH) {
					urgentOpenNeedsCount++;
				}
				if (validUntil != null && !validUntil.isAfter(expiringSoonCutoff)) {
					approachingExpiryNeedsCount++;
				}
			}

			BigDecimal ratio = verifiedQty.divide(requiredQty, 6, RoundingMode.HALF_UP);
			eligibleCount++;
			if (isFulfilled) {
				fullyFulfilledEligibleCount++;
			}
			sumOfRatios = sumOfRatios.add(ratio);

			GroupAccumulator catAcc = categoryAccumulators.computeIfAbsent(category, GroupAccumulator::new);
			catAcc.add(isFulfilled, isPartiallyFulfilled, ratio);

			String areaKey = rawArea.toLowerCase(Locale.ROOT);
			GroupAccumulator areaAcc = areaAccumulators.computeIfAbsent(areaKey, k -> new GroupAccumulator(rawArea));
			areaAcc.add(isFulfilled, isPartiallyFulfilled, ratio);
		}

		BigDecimal avgFulfilmentPct = eligibleCount == 0
			? null
			: sumOfRatios.multiply(HUNDRED).divide(BigDecimal.valueOf(eligibleCount), 2, RoundingMode.HALF_UP);
		BigDecimal fullRatePct = eligibleCount == 0
			? null
			: BigDecimal.valueOf(fullyFulfilledEligibleCount)
				.multiply(HUNDRED)
				.divide(BigDecimal.valueOf(eligibleCount), 2, RoundingMode.HALF_UP);

		List<CategoryFulfilmentDTO> categoryFulfilment = categoryAccumulators.values().stream()
			.map(acc -> new CategoryFulfilmentDTO(
				acc.displayName,
				acc.eligibleCount,
				acc.fulfilledCount,
				acc.partiallyFulfilledCount,
				acc.averagePercentage()
			))
			.toList();

		List<AreaFulfilmentDTO> areaFulfilment = areaAccumulators.values().stream()
			.sorted(Comparator.comparingLong((GroupAccumulator a) -> a.eligibleCount).reversed()
				.thenComparing(a -> a.displayName, String.CASE_INSENSITIVE_ORDER))
			.limit(AREA_LIMIT)
			.map(acc -> new AreaFulfilmentDTO(
				acc.displayName,
				acc.eligibleCount,
				acc.fulfilledCount,
				acc.partiallyFulfilledCount,
				acc.averagePercentage()
			))
			.toList();

		NeedMetrics result = new NeedMetrics();
		result.totalNeeds = totalNeeds;
		result.pendingCount = pending;
		result.activeOpenNeedsCount = activeOpenNeedsCount;
		result.partiallyFulfilledStatusCount = partiallyFulfilledStatus;
		result.fulfilledStatusCount = fulfilledStatus;
		result.expiredStatusCount = expiredStatus;
		result.rejectedStatusCount = rejectedStatus;
		result.cancelledStatusCount = cancelledStatus;
		result.urgentOpenNeedsCount = urgentOpenNeedsCount;
		result.approachingExpiryCount = approachingExpiryNeedsCount;
		result.eligibleVerifiedCount = eligibleCount;
		result.averageVerifiedFulfilmentPct = avgFulfilmentPct;
		result.fullyFulfilledNeedRate = fullRatePct;
		result.needStatusDistribution = distribution;
		result.categoryFulfilment = categoryFulfilment;
		result.areaFulfilment = areaFulfilment;
		return result;
	}

	private OfferMetrics computeOfferMetrics(LocalDateTime now, LocalDateTime expiringSoonCutoff) {
		List<Object[]> offerRows = resourceOfferRepo.findDashboardOfferProjections();
		Map<Long, BigDecimal> reservedByOffer = toIdBigDecimalMap(allocationRepo.sumActiveReservedGroupedByAllOffers());
		Map<Long, BigDecimal> verifiedByOffer = toIdBigDecimalMap(allocationRepo.sumVerifiedDeliveredGroupedByAllOffers());

		OfferMetrics metrics = new OfferMetrics();
		metrics.totalOffers = offerRows.size();

		for (Object[] row : offerRows) {
			Long offerId = (Long) row[0];
			OfferStatus status = (OfferStatus) row[1];
			BigDecimal offeredQty = row[2] != null ? (BigDecimal) row[2] : BigDecimal.ZERO;
			LocalDateTime availableFrom = (LocalDateTime) row[3];
			LocalDateTime availableUntil = (LocalDateTime) row[4];
			VerificationStatus partnerVerif = (VerificationStatus) row[5];

			BigDecimal reserved = reservedByOffer.getOrDefault(offerId, BigDecimal.ZERO);
			BigDecimal verified = verifiedByOffer.getOrDefault(offerId, BigDecimal.ZERO);
			BigDecimal remaining = offeredQty.subtract(reserved).subtract(verified);
			if (remaining.compareTo(BigDecimal.ZERO) < 0) {
				remaining = BigDecimal.ZERO;
			}

			if (status == OfferStatus.WITHDRAWN) {
				metrics.withdrawnOffers++;
				continue;
			}
			boolean timeExpired = availableUntil == null || !availableUntil.isAfter(now);
			if (status == OfferStatus.EXPIRED || (timeExpired && status != OfferStatus.EXHAUSTED)) {
				metrics.expiredOffers++;
				continue;
			}
			if (status == OfferStatus.EXHAUSTED || remaining.compareTo(BigDecimal.ZERO) <= 0) {
				metrics.exhaustedOffers++;
				continue;
			}
			if (partnerVerif == VerificationStatus.VERIFIED) {
				if (availableFrom != null && availableFrom.isAfter(now)) {
					metrics.scheduledOffers++;
				} else {
					metrics.availableOffers++;
					if (!availableUntil.isAfter(expiringSoonCutoff)) {
						metrics.approachingExpiryCount++;
					}
				}
			}
		}

		return metrics;
	}

	private VerificationMetrics computeVerificationMetrics() {
		List<Object[]> rows = dispatchTaskRepo.findDashboardDeliveryVerificationProjections();
		VerificationMetrics metrics = new VerificationMetrics();
		for (Object[] row : rows) {
			DispatchStatus status = (DispatchStatus) row[1];
			DeliveryVerificationStatus verifStatus = (DeliveryVerificationStatus) row[2];
			boolean hasDiscrepancy = row[3] != null && (Boolean) row[3];
			boolean discrepancyResolved = row[4] != null && (Boolean) row[4];

			if (hasDiscrepancy && !discrepancyResolved && status != DispatchStatus.CANCELLED) {
				metrics.unresolvedDiscrepancies++;
			}

			if (status == DispatchStatus.CONFIRMED || verifStatus == DeliveryVerificationStatus.VERIFIED) {
				metrics.verifiedDeliveries++;
			} else if (status == DispatchStatus.DELIVERED) {
				metrics.pendingVerification++;
				if (verifStatus == DeliveryVerificationStatus.UNDER_REVIEW) {
					metrics.underReview++;
				} else if (verifStatus == DeliveryVerificationStatus.REJECTED) {
					metrics.rejectedEvidence++;
				} else {
					metrics.awaitingAck++;
				}
			}
		}
		return metrics;
	}

	private List<DashboardAttentionDTO> buildAttentionItems(
			long pendingPartners,
			NeedMetrics needMetrics,
			OfferMetrics offerMetrics,
			long overdueTasks,
			long declinedTasks,
			VerificationMetrics verifMetrics) {
		List<DashboardAttentionDTO> items = new ArrayList<>();
		if (pendingPartners > 0) {
			items.add(new DashboardAttentionDTO(
				"PENDING_PARTNERS",
				"Pending Partner Verification",
				pendingPartners + " partner organization(s) awaiting coordinator verification.",
				pendingPartners,
				"HIGH",
				"/coordinator/partners?status=PENDING"
			));
		}
		if (needMetrics.pendingCount > 0) {
			items.add(new DashboardAttentionDTO(
				"PENDING_NEEDS",
				"Needs Awaiting Verification",
				needMetrics.pendingCount + " community need(s) pending coordinator review.",
				needMetrics.pendingCount,
				"HIGH",
				"/coordinator/needs?status=PENDING"
			));
		}
		if (needMetrics.urgentOpenNeedsCount > 0) {
			items.add(new DashboardAttentionDTO(
				"URGENT_OPEN_NEEDS",
				"Critical / High Urgency Open Needs",
				needMetrics.urgentOpenNeedsCount + " high-priority verified need(s) active.",
				needMetrics.urgentOpenNeedsCount,
				"CRITICAL",
				"/coordinator/needs?activeOnly=true"
			));
		}
		if (needMetrics.approachingExpiryCount > 0) {
			items.add(new DashboardAttentionDTO(
				"EXPIRING_NEEDS",
				"Needs Approaching Expiry (48h)",
				needMetrics.approachingExpiryCount + " unfulfilled open need(s) expire within 48 hours.",
				needMetrics.approachingExpiryCount,
				"MEDIUM",
				"/coordinator/needs?activeOnly=true"
			));
		}
		if (offerMetrics.approachingExpiryCount > 0) {
			items.add(new DashboardAttentionDTO(
				"EXPIRING_OFFERS",
				"Resource Offers Approaching Expiry (48h)",
				offerMetrics.approachingExpiryCount + " available offer(s) expire within 48 hours.",
				offerMetrics.approachingExpiryCount,
				"MEDIUM",
				"/coordinator/offers"
			));
		}
		if (overdueTasks > 0) {
			items.add(new DashboardAttentionDTO(
				"OVERDUE_DISPATCHES",
				"Overdue Dispatch Tasks",
				overdueTasks + " active dispatch task(s) passed planned delivery deadline.",
				overdueTasks,
				"CRITICAL",
				"/coordinator/dispatch?overdue=true"
			));
		}
		if (declinedTasks > 0) {
			items.add(new DashboardAttentionDTO(
				"DECLINED_DISPATCHES",
				"Declined Tasks Needing Reassignment",
				declinedTasks + " dispatch task(s) declined by volunteer and await reassignment.",
				declinedTasks,
				"HIGH",
				"/coordinator/dispatch?status=DECLINED"
			));
		}
		if (verifMetrics.pendingVerification > 0) {
			items.add(new DashboardAttentionDTO(
				"PENDING_VERIFICATION",
				"Deliveries Awaiting Verification",
				verifMetrics.pendingVerification + " reported delivery(ies) awaiting acknowledgement or review.",
				verifMetrics.pendingVerification,
				"HIGH",
				"/coordinator/deliveries"
			));
		}
		if (verifMetrics.rejectedEvidence > 0) {
			items.add(new DashboardAttentionDTO(
				"REJECTED_EVIDENCE",
				"Rejected Delivery Evidence",
				verifMetrics.rejectedEvidence + " delivery(ies) have rejected proof awaiting volunteer resubmission.",
				verifMetrics.rejectedEvidence,
				"MEDIUM",
				"/coordinator/deliveries?view=ALL&verificationStatus=REJECTED"
			));
		}
		if (verifMetrics.unresolvedDiscrepancies > 0) {
			items.add(new DashboardAttentionDTO(
				"UNRESOLVED_DISCREPANCIES",
				"Unresolved Delivery Discrepancies",
				verifMetrics.unresolvedDiscrepancies + " delivery discrepancy report(s) require coordinator resolution.",
				verifMetrics.unresolvedDiscrepancies,
				"CRITICAL",
				"/coordinator/deliveries?hasDiscrepancy=true"
			));
		}
		return items;
	}

	private DashboardActivityDTO toActivityDTO(AuditEvent event) {
		return new DashboardActivityDTO(
			event.getEntityType(),
			event.getEntityId(),
			event.getAction(),
			event.getDescription(),
			event.getActor() != null ? event.getActor().getName() : "System",
			event.getCreatedAt()
		);
	}

	private User loadCoordinator(String email) {
		User user = userRepo.findByEmail(DispatchSupport.normalizeEmail(email))
			.orElseThrow(() -> new ResourceNotFoundException("Authenticated coordinator not found."));
		if (user.getRole() != Role.COORDINATOR) {
			throw new AccessDeniedException("Only field coordinators can access the coordinator dashboard.");
		}
		return user;
	}

	private <E extends Enum<E>> Map<E, Long> toEnumCountMap(List<Object[]> rows, Class<E> enumType) {
		Map<E, Long> map = new EnumMap<>(enumType);
		for (Object[] row : rows) {
			if (row[0] != null && enumType.isInstance(row[0])) {
				map.put(enumType.cast(row[0]), row[1] != null ? ((Number) row[1]).longValue() : 0L);
			}
		}
		return map;
	}

	private Map<Long, BigDecimal> toIdBigDecimalMap(List<Object[]> rows) {
		Map<Long, BigDecimal> map = new HashMap<>();
		for (Object[] row : rows) {
			if (row[0] != null && row[1] != null) {
				map.put((Long) row[0], (BigDecimal) row[1]);
			}
		}
		return map;
	}

	private static final class GroupAccumulator {
		private final String displayName;
		private long eligibleCount;
		private long fulfilledCount;
		private long partiallyFulfilledCount;
		private BigDecimal ratioSum = BigDecimal.ZERO;

		private GroupAccumulator(String displayName) {
			this.displayName = displayName;
		}

		private void add(boolean fulfilled, boolean partiallyFulfilled, BigDecimal ratio) {
			eligibleCount++;
			if (fulfilled) {
				fulfilledCount++;
			} else if (partiallyFulfilled) {
				partiallyFulfilledCount++;
			}
			ratioSum = ratioSum.add(ratio);
		}

		private BigDecimal averagePercentage() {
			if (eligibleCount == 0) {
				return null;
			}
			return ratioSum.multiply(HUNDRED).divide(BigDecimal.valueOf(eligibleCount), 2, RoundingMode.HALF_UP);
		}
	}

	private static final class NeedMetrics {
		long totalNeeds;
		long pendingCount;
		long activeOpenNeedsCount;
		long partiallyFulfilledStatusCount;
		long fulfilledStatusCount;
		long expiredStatusCount;
		long rejectedStatusCount;
		long cancelledStatusCount;
		long urgentOpenNeedsCount;
		long approachingExpiryCount;
		long eligibleVerifiedCount;
		BigDecimal averageVerifiedFulfilmentPct;
		BigDecimal fullyFulfilledNeedRate;
		List<StatusCountDTO> needStatusDistribution;
		List<CategoryFulfilmentDTO> categoryFulfilment;
		List<AreaFulfilmentDTO> areaFulfilment;
	}

	private static final class OfferMetrics {
		long totalOffers;
		long availableOffers;
		long scheduledOffers;
		long exhaustedOffers;
		long expiredOffers;
		long withdrawnOffers;
		long approachingExpiryCount;
	}

	private static final class VerificationMetrics {
		long pendingVerification;
		long awaitingAck;
		long underReview;
		long rejectedEvidence;
		long unresolvedDiscrepancies;
		long verifiedDeliveries;
	}
}
