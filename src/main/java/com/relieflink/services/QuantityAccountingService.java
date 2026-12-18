package com.relieflink.services;

import java.math.BigDecimal;

import com.relieflink.dto.QuantitySummaryDTO;
import com.relieflink.models.AidNeed;
import com.relieflink.models.ResourceOffer;

public interface QuantityAccountingService {

	QuantitySummaryDTO getNeedQuantitySummary(AidNeed need);

	QuantitySummaryDTO getOfferQuantitySummary(ResourceOffer offer);

	BigDecimal getNeedActiveReservedQuantity(Long needId);

	BigDecimal getNeedVerifiedDeliveredQuantity(Long needId);

	BigDecimal getOfferActiveReservedQuantity(Long offerId);

	BigDecimal getOfferVerifiedDeliveredQuantity(Long offerId);

	boolean hasActiveNeedAllocations(Long needId);

	boolean hasActiveOfferCommitments(Long offerId);

	String deriveAllocationIndicator(
		BigDecimal totalQuantity,
		BigDecimal activeReservedQuantity,
		BigDecimal verifiedDeliveredQuantity
	);
}
