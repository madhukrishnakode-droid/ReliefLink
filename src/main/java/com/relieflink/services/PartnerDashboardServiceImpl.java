package com.relieflink.services;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.relieflink.dto.AllocationResponse;
import com.relieflink.dto.ContributionDTO;
import com.relieflink.dto.DashboardAttentionDTO;
import com.relieflink.dto.PartnerDashboardDTO;
import com.relieflink.dto.ResourceContributionSummaryDTO;
import com.relieflink.dto.StatusCountDTO;
import com.relieflink.exceptions.ResourceNotFoundException;
import com.relieflink.models.AllocationStatus;
import com.relieflink.models.DeliveryVerificationStatus;
import com.relieflink.models.DispatchStatus;
import com.relieflink.models.OfferStatus;
import com.relieflink.models.PartnerOrganization;
import com.relieflink.models.ResourceOffer;
import com.relieflink.models.Role;
import com.relieflink.models.User;
import com.relieflink.models.VerificationStatus;
import com.relieflink.repos.AllocationRepo;
import com.relieflink.repos.DispatchTaskRepo;
import com.relieflink.repos.PartnerRepo;
import com.relieflink.repos.ResourceOfferRepo;
import com.relieflink.repos.UserRepo;

@Service
public class PartnerDashboardServiceImpl implements PartnerDashboardService {

	private static final int OFFER_SUMMARY_LIMIT = 8;
	private static final int PREVIEW_LIMIT = 5;

	@Autowired
	private UserRepo userRepo;

	@Autowired
	private PartnerRepo partnerRepo;

	@Autowired
	private ResourceOfferRepo resourceOfferRepo;

	@Autowired
	private AllocationRepo allocationRepo;

	@Autowired
	private DispatchTaskRepo dispatchTaskRepo;

	@Autowired
	private AllocationService allocationService;

	@Autowired
	private DeliveryProofService deliveryProofService;

	@Override
	@Transactional(readOnly = true)
	public PartnerDashboardDTO getDashboard(String partnerEmail) {
		User partnerUser = loadPartnerUser(partnerEmail);
		LocalDateTime now = LocalDateTime.now();
		LocalDateTime expiringSoonCutoff = now.plusHours(48);

		PartnerDashboardDTO dto = new PartnerDashboardDTO();
		dto.setGeneratedAt(now);

		PartnerOrganization org = partnerRepo.findByUserId(partnerUser.getId()).orElse(null);
		if (org == null) {
			dto.setOrganizationProfileExists(false);
			dto.setVerifiedOrganization(false);
			dto.setOfferStatusDistribution(List.of(
				new StatusCountDTO("AVAILABLE", "Available", 0),
				new StatusCountDTO("SCHEDULED", "Scheduled", 0),
				new StatusCountDTO("EXHAUSTED", "Exhausted", 0),
				new StatusCountDTO("EXPIRED", "Expired", 0),
				new StatusCountDTO("WITHDRAWN", "Withdrawn", 0)
			));
			dto.setResourceContributionSummaries(List.of());
			dto.setRecentAllocations(List.of());
			dto.setRecentContributions(List.of());
			dto.setAttentionItems(List.of(new DashboardAttentionDTO(
				"MISSING_ORGANIZATION",
				"Organization Profile Required",
				"Register your organization profile so coordinators can verify your account for resource offers.",
				1,
				"HIGH",
				"/partner/organization/register"
			)));
			return dto;
		}

		boolean isVerified = org.getVerificationStatus() == VerificationStatus.VERIFIED;
		dto.setOrganizationProfileExists(true);
		dto.setVerifiedOrganization(isVerified);
		dto.setOrganizationId(org.getId());
		dto.setOrganizationName(org.getName());
		dto.setOrganizationType(org.getType());
		dto.setServiceArea(org.getServiceArea());
		dto.setVerificationStatus(org.getVerificationStatus());
		dto.setVerificationRemarks(org.getVerificationRemarks());
		dto.setVerifiedAt(org.getVerifiedAt());

		// 1. Partner Offers & Centralized Quantity Summaries
		List<ResourceOffer> offers = resourceOfferRepo.findAllByPartnerIdOrderByCreatedAtDesc(org.getId());
		List<Long> offerIds = offers.stream().map(ResourceOffer::getId).toList();
		Map<Long, BigDecimal> reservedByOffer = offerIds.isEmpty()
			? Map.of()
			: toIdBigDecimalMap(allocationRepo.sumActiveReservedGroupedByOfferId(offerIds));
		Map<Long, BigDecimal> verifiedByOffer = offerIds.isEmpty()
			? Map.of()
			: toIdBigDecimalMap(allocationRepo.sumVerifiedDeliveredGroupedByOfferId(offerIds));

		long availableBucketCount = 0;
		long eligibleAvailableCount = 0;
		long scheduledCount = 0;
		long exhaustedCount = 0;
		long expiredCount = 0;
		long withdrawnCount = 0;
		long expiringSoonCount = 0;

		List<ResourceContributionSummaryDTO> summaries = new ArrayList<>();
		for (ResourceOffer offer : offers) {
			BigDecimal offeredQty = offer.getQuantity() != null ? offer.getQuantity() : BigDecimal.ZERO;
			BigDecimal activeReserved = reservedByOffer.getOrDefault(offer.getId(), BigDecimal.ZERO);
			BigDecimal verifiedDelivered = verifiedByOffer.getOrDefault(offer.getId(), BigDecimal.ZERO);
			BigDecimal remainingUncommitted = offeredQty.subtract(activeReserved).subtract(verifiedDelivered);
			if (remainingUncommitted.compareTo(BigDecimal.ZERO) < 0) {
				remainingUncommitted = BigDecimal.ZERO;
			}

			OfferStatus status = offer.getStatus();
			LocalDateTime availableFrom = offer.getAvailableFrom();
			LocalDateTime availableUntil = offer.getAvailableUntil();

			boolean timeExpired = availableUntil == null || !availableUntil.isAfter(now);
			boolean isUpcoming = availableFrom != null && availableFrom.isAfter(now);

			String note;
			BigDecimal currentlyAllocatable = BigDecimal.ZERO;
			boolean allocatable = false;

			if (status == OfferStatus.WITHDRAWN) {
				withdrawnCount++;
				note = "Offer withdrawn (uncommitted quantity not allocatable)";
			} else if (status == OfferStatus.EXPIRED || (timeExpired && status != OfferStatus.EXHAUSTED)) {
				expiredCount++;
				note = "Offer expired (uncommitted quantity is not currently allocatable)";
			} else if (status == OfferStatus.EXHAUSTED || remainingUncommitted.compareTo(BigDecimal.ZERO) <= 0) {
				exhaustedCount++;
				note = "Fully allocated or fulfilled";
			} else if (isUpcoming) {
				scheduledCount++;
				note = "Scheduled to become available at " + availableFrom;
			} else {
				availableBucketCount++;
				if (isVerified) {
					eligibleAvailableCount++;
					currentlyAllocatable = remainingUncommitted;
					allocatable = true;
					note = "Currently available for allocation";
					if (!availableUntil.isAfter(expiringSoonCutoff)) {
						expiringSoonCount++;
					}
				} else {
					note = "Awaiting partner organization verification";
				}
			}

			if (summaries.size() < OFFER_SUMMARY_LIMIT) {
				summaries.add(new ResourceContributionSummaryDTO(
					offer.getId(),
					offer.getResourceName(),
					offer.getCategory(),
					offer.getUnit(),
					offeredQty,
					activeReserved,
					verifiedDelivered,
					remainingUncommitted,
					currentlyAllocatable,
					status,
					allocatable,
					note
				));
			}
		}

		dto.setTotalOffers(offers.size());
		dto.setAvailableOffers(eligibleAvailableCount);
		dto.setScheduledOffers(scheduledCount);
		dto.setExhaustedOffers(exhaustedCount);
		dto.setExpiredOffers(expiredCount);
		dto.setWithdrawnOffers(withdrawnCount);
		dto.setOfferStatusDistribution(List.of(
			new StatusCountDTO("AVAILABLE", "Available", availableBucketCount),
			new StatusCountDTO("SCHEDULED", "Scheduled", scheduledCount),
			new StatusCountDTO("EXHAUSTED", "Exhausted", exhaustedCount),
			new StatusCountDTO("EXPIRED", "Expired", expiredCount),
			new StatusCountDTO("WITHDRAWN", "Withdrawn", withdrawnCount)
		));
		dto.setResourceContributionSummaries(summaries);

		// 2. Partner Allocations & Dispatch progress
		Map<AllocationStatus, Long> allocCounts = toEnumCountMap(
			allocationRepo.countGroupedByStatusForPartner(org.getId()),
			AllocationStatus.class
		);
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

		long upcomingPickups = 0;
		long inTransitDeliveries = 0;
		long pendingVerification = 0;
		long verifiedDeliveries = 0;

		for (Object[] row : dispatchTaskRepo.findPartnerDispatchProjections(org.getId())) {
			DispatchStatus dStatus = (DispatchStatus) row[0];
			DeliveryVerificationStatus vStatus = (DeliveryVerificationStatus) row[1];
			LocalDateTime plannedPickupAt = (LocalDateTime) row[2];

			if ((dStatus == DispatchStatus.ASSIGNED || dStatus == DispatchStatus.ACCEPTED)
					&& plannedPickupAt != null
					&& !plannedPickupAt.isBefore(now)) {
				upcomingPickups++;
			}
			if (dStatus == DispatchStatus.PICKED_UP) {
				inTransitDeliveries++;
			}
			if (dStatus == DispatchStatus.CONFIRMED || vStatus == DeliveryVerificationStatus.VERIFIED) {
				verifiedDeliveries++;
			} else if (dStatus == DispatchStatus.DELIVERED) {
				pendingVerification++;
			}
		}

		dto.setUpcomingPickups(upcomingPickups);
		dto.setInTransitDeliveries(inTransitDeliveries);
		dto.setPendingDeliveryVerification(pendingVerification);
		dto.setVerifiedDeliveries(verifiedDeliveries);

		// 3. Reused recent previews (max 5 each, org-scoped, privacy-safe)
		List<AllocationResponse> recentAllocations = allocationService.getPartnerAllocations(
			partnerEmail, null, null, null, null, 0, PREVIEW_LIMIT, "createdAt,desc"
		).getContent();
		List<ContributionDTO> recentContributions = deliveryProofService.getPartnerContributions(
			partnerEmail, null, null, null, null, null, null, 0, PREVIEW_LIMIT, "confirmedAt,desc"
		).getContent();

		dto.setRecentAllocations(recentAllocations);
		dto.setRecentContributions(recentContributions);

		// 4. Partner Attention Items
		List<DashboardAttentionDTO> attentionItems = new ArrayList<>();
		if (org.getVerificationStatus() == VerificationStatus.PENDING) {
			attentionItems.add(new DashboardAttentionDTO(
				"ORG_VERIFICATION_PENDING",
				"Organization Verification Pending",
				"Your organization is awaiting coordinator approval before you can publish offers.",
				1,
				"HIGH",
				"/partner/organization"
			));
		} else if (org.getVerificationStatus() == VerificationStatus.REJECTED) {
			attentionItems.add(new DashboardAttentionDTO(
				"ORG_VERIFICATION_REJECTED",
				"Organization Application Rejected",
				"Review coordinator remarks, update details, and resubmit for verification.",
				1,
				"CRITICAL",
				"/partner/organization"
			));
		}
		if (expiringSoonCount > 0) {
			attentionItems.add(new DashboardAttentionDTO(
				"OFFERS_EXPIRING_SOON",
				"Offers Approaching Expiry (48h)",
				expiringSoonCount + " active offer(s) expire within 48 hours.",
				expiringSoonCount,
				"MEDIUM",
				"/partner/offers"
			));
		}
		if (reservedAlloc > 0) {
			attentionItems.add(new DashboardAttentionDTO(
				"ALLOCATIONS_AWAITING_DISPATCH",
				"Allocations Awaiting Dispatch / Pickup",
				reservedAlloc + " reserved allocation(s) awaiting volunteer dispatch.",
				reservedAlloc,
				"INFO",
				"/partner/allocations?status=RESERVED"
			));
		}
		if (upcomingPickups > 0) {
			attentionItems.add(new DashboardAttentionDTO(
				"UPCOMING_PICKUPS",
				"Upcoming Scheduled Pickups",
				upcomingPickups + " volunteer pickup(s) scheduled.",
				upcomingPickups,
				"LOW",
				"/partner/allocations?status=DISPATCHED"
			));
		}
		if (pendingVerification > 0) {
			attentionItems.add(new DashboardAttentionDTO(
				"DELIVERIES_AWAITING_VERIFICATION",
				"Deliveries Awaiting Verification",
				pendingVerification + " delivered shipment(s) awaiting final confirmation before counting as verified contributions.",
				pendingVerification,
				"MEDIUM",
				"/partner/allocations?status=DISPATCHED"
			));
		}
		dto.setAttentionItems(attentionItems);

		return dto;
	}

	private User loadPartnerUser(String email) {
		User user = userRepo.findByEmail(DispatchSupport.normalizeEmail(email))
			.orElseThrow(() -> new ResourceNotFoundException("Authenticated partner user not found."));
		if (user.getRole() != Role.PARTNER) {
			throw new AccessDeniedException("Only partner users can access the partner dashboard.");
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
}
