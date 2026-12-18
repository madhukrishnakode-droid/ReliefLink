package com.sample.reliefLink.offer.service;

import com.sample.reliefLink.offer.dto.ResourceOfferResponseDTO;

import java.math.BigDecimal;

/**
 * Integration contract for the Field Coordinator Allocation module.
 *
 * <p>All quantity reservations and releases MUST run inside a database transaction
 * using {@code ResourceOfferRepository.findByIdForAllocation(offerId)} (which acquires
 * a {@code PESSIMISTIC_WRITE} lock on the {@code resource_offers} row) so concurrent
 * partner quantity edits and coordinator allocations cannot over-allocate resources.
 */
public interface OfferAllocationContract {

    /**
     * Reserves {@code amount} from an eligible, verified, unexpired resource offer.
     * Rejects cancelled, expired, unstarted, unverified, or insufficient-stock offers.
     */
    ResourceOfferResponseDTO reserveQuantity(Long offerId, BigDecimal amount, String coordinatorEmail);

    /**
     * Releases previously reserved {@code amount} back to {@code availableQuantity}
     * (e.g., when an allocation is reversed before dispatch).
     */
    ResourceOfferResponseDTO releaseQuantity(Long offerId, BigDecimal amount, String actorEmail);
}
