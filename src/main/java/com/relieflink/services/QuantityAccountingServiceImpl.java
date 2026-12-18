package com.relieflink.services;

import java.math.BigDecimal;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.relieflink.dto.QuantitySummaryDTO;
import com.relieflink.exceptions.ConflictException;
import com.relieflink.models.AidNeed;
import com.relieflink.models.AllocationStatus;
import com.relieflink.models.ResourceOffer;
import com.relieflink.repos.AllocationRepo;

@Service
public class QuantityAccountingServiceImpl implements QuantityAccountingService {

	public static final List<AllocationStatus> ACTIVE_RESERVATION_STATUSES = List.of(
		AllocationStatus.RESERVED,
		AllocationStatus.PROPOSED,
		AllocationStatus.CONFIRMED,
		AllocationStatus.DISPATCHED,
		AllocationStatus.DELIVERED
	);

	@Autowired
	private AllocationRepo allocationRepo;

	@Override
	@Transactional(readOnly = true)
	public QuantitySummaryDTO getNeedQuantitySummary(AidNeed need) {
		if (need == null || need.getId() == null) {
			throw new IllegalArgumentException("AidNeed with a persisted ID is required.");
		}
		BigDecimal total = safeQuantity(need.getQuantity());
		BigDecimal activeReserved = getNeedActiveReservedQuantity(need.getId());
		BigDecimal verifiedDelivered = getNeedVerifiedDeliveredQuantity(need.getId());
		return buildSummary("Community need #" + need.getId(), total, activeReserved, verifiedDelivered);
	}

	@Override
	@Transactional(readOnly = true)
	public QuantitySummaryDTO getOfferQuantitySummary(ResourceOffer offer) {
		if (offer == null || offer.getId() == null) {
			throw new IllegalArgumentException("ResourceOffer with a persisted ID is required.");
		}
		BigDecimal total = safeQuantity(offer.getQuantity());
		BigDecimal activeReserved = getOfferActiveReservedQuantity(offer.getId());
		BigDecimal verifiedDelivered = getOfferVerifiedDeliveredQuantity(offer.getId());
		return buildSummary("Resource offer #" + offer.getId(), total, activeReserved, verifiedDelivered);
	}

	@Override
	@Transactional(readOnly = true)
	public BigDecimal getNeedActiveReservedQuantity(Long needId) {
		return safeQuantity(allocationRepo.sumActiveReservedQuantityByNeedId(needId));
	}

	@Override
	@Transactional(readOnly = true)
	public BigDecimal getNeedVerifiedDeliveredQuantity(Long needId) {
		return safeQuantity(allocationRepo.sumVerifiedDeliveredQuantityByNeedId(needId));
	}

	@Override
	@Transactional(readOnly = true)
	public BigDecimal getOfferActiveReservedQuantity(Long offerId) {
		return safeQuantity(allocationRepo.sumActiveReservedQuantityByOfferId(offerId));
	}

	@Override
	@Transactional(readOnly = true)
	public BigDecimal getOfferVerifiedDeliveredQuantity(Long offerId) {
		return safeQuantity(allocationRepo.sumVerifiedDeliveredQuantityByOfferId(offerId));
	}

	@Override
	@Transactional(readOnly = true)
	public boolean hasActiveNeedAllocations(Long needId) {
		return allocationRepo.existsByNeedIdAndStatusIn(needId, ACTIVE_RESERVATION_STATUSES)
			|| getNeedVerifiedDeliveredQuantity(needId).compareTo(BigDecimal.ZERO) > 0;
	}

	@Override
	@Transactional(readOnly = true)
	public boolean hasActiveOfferCommitments(Long offerId) {
		return allocationRepo.existsByOfferIdAndStatusIn(offerId, ACTIVE_RESERVATION_STATUSES)
			|| getOfferVerifiedDeliveredQuantity(offerId).compareTo(BigDecimal.ZERO) > 0;
	}

	@Override
	public String deriveAllocationIndicator(
			BigDecimal totalQuantity,
			BigDecimal activeReservedQuantity,
			BigDecimal verifiedDeliveredQuantity) {
		BigDecimal total = safeQuantity(totalQuantity);
		BigDecimal committed = safeQuantity(activeReservedQuantity).add(safeQuantity(verifiedDeliveredQuantity));
		if (committed.compareTo(BigDecimal.ZERO) <= 0) {
			return "NOT_ALLOCATED";
		}
		if (committed.compareTo(total) < 0) {
			return "PARTIALLY_ALLOCATED";
		}
		return "FULLY_ALLOCATED";
	}

	private QuantitySummaryDTO buildSummary(
			String label,
			BigDecimal total,
			BigDecimal activeReserved,
			BigDecimal verifiedDelivered) {
		BigDecimal committed = activeReserved.add(verifiedDelivered);
		BigDecimal remainingAllocatable = total.subtract(committed);
		BigDecimal remainingUnfulfilled = total.subtract(verifiedDelivered);

		if (remainingAllocatable.compareTo(BigDecimal.ZERO) < 0
				|| remainingUnfulfilled.compareTo(BigDecimal.ZERO) < 0) {
			throw new ConflictException(
				label + " has an inconsistent quantity state (committed " + committed
				+ " exceeds total " + total + ")."
			);
		}

		String indicator = deriveAllocationIndicator(total, activeReserved, verifiedDelivered);
		return new QuantitySummaryDTO(
			total,
			activeReserved,
			verifiedDelivered,
			remainingAllocatable,
			remainingUnfulfilled,
			indicator
		);
	}

	private BigDecimal safeQuantity(BigDecimal value) {
		return value != null ? value : BigDecimal.ZERO;
	}
}
