# ReliefLink – Team Integration Guide

This document defines the integration contracts between the **Partner Organization** module and teammate modules (**Field Coordinator / Allocation** and **Volunteer / Dispatch**).

## 1. Field Coordinator Resource Catalogue API
Field Coordinators (`Role.COORDINATOR`) browse eligible offers through a dedicated read-only endpoint without weakening partner ownership rules on `/api/offers/**`:

- **Endpoint**: `GET /api/coordinator/offers`
- **Query Params**: `category`, `area`, `keyword`, `page`, `size`, `sortBy`, `sortDir`
- **Eligibility Rules Enforced Server-Side**:
  - `partner.verificationStatus == VERIFIED`
  - `status IN (AVAILABLE, PARTIALLY_ALLOCATED)`
  - `availableQuantity > 0`
  - `availableFrom <= NOW() < availableUntil`

## 2. Transactional Allocation Contract (`OfferAllocationContract`)
The teammate `Allocation` module (linking `AidNeed` and `ResourceOffer`) must **not** subtract quantities directly without locking. Instead, inject `OfferAllocationContract` (implemented by `ResourceOfferService`):

- `reserveQuantity(Long offerId, BigDecimal amount, String coordinatorEmail)`
- `releaseQuantity(Long offerId, BigDecimal amount, String actorEmail)`

Internally, both methods acquire `LockModeType.PESSIMISTIC_WRITE` via `ResourceOfferRepository.findByIdForAllocation(offerId)` inside `@Transactional`, guaranteeing:
- Concurrent partner quantity edits (`PATCH /api/offers/{id}/quantity`) and coordinator allocations serialize cleanly.
- `availableQuantity` never drops below `0`.
- Status transitions automatically between `AVAILABLE`, `PARTIALLY_ALLOCATED`, and `FULLY_ALLOCATED`.

## 3. Domain Entities Pending Team Integration
The following entities belong to teammate modules and are intentionally **not** duplicated here:
- `AidNeed` (Field Coordinator module)
- `Allocation` (Field Coordinator / Allocation engine linking `AidNeed` <-> `ResourceOffer`)
- `DispatchTask` (Volunteer Dispatch module)
- `DeliveryProof` (Volunteer Delivery Verification module)

`GET /api/partners/me/dashboard` returns `integrationMetrics.allocationModuleConnected = false` and `null` counts for `totalAllocations`, `pendingDispatches`, and `completedDeliveries` until those modules are wired in.
