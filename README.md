# ReliefLink

ReliefLink is a full-stack Disaster Resource Coordination platform that connects partner organizations, field coordinators, and volunteers to coordinate verified community needs, resource offers, allocations, and field deliveries.

> **Disclaimer:** ReliefLink is intended for non-emergency humanitarian resource coordination and is not a replacement for official emergency services. Immediate threats to life or safety must be directed to official emergency services.

## Current Implementation Status

- **Module 1 – Project Foundation:** Completed
- **Module 2 – Authentication and Authorization:** Completed
- **Module 3 – Partner Organization Management:** Completed
- **Module 4 – Community Needs Management:** Completed
- **Module 5 – Resource Offer Management:** Completed
- **Module 6 – Resource Matching and Allocation:** Completed
- **Module 7 – Dispatch and Volunteer Management:** Completed
- **Module 8 – Delivery and Verified Fulfilment:** Completed
  - Extended `DispatchTask` (`reportedDeliveredQty`, `deliveryRemarks`, `discrepancyType`, `discrepancyRemarks`, `discrepancyReportedAt`) and `DeliveryProof` (`verificationStatus`, `verificationMethod`, nullable `acknowledgementCodeHash`, `acknowledgementIssuedAt`, `acknowledgementExpiresAt`, `acknowledgementUsedAt`, `acknowledgementAttemptCount`, `acknowledgementGenerationCount`, `lastAcknowledgementGeneratedAt`, `submittedBy`, `submittedAt`, `reviewedBy`, `reviewedAt`, `rejectionReason`, `reviewRemarks`, `@Version`)
  - Volunteer physical handover & evidence lifecycle (`PATCH /api/volunteer/tasks/{id}/pickup`, `PATCH /api/volunteer/tasks/{id}/deliver`, `POST /api/volunteer/tasks/{id}/discrepancy`, `POST /api/volunteer/tasks/{id}/acknowledge`, `POST /api/volunteer/tasks/{id}/proof` [JSON & multipart <= 5 MB], `POST /api/volunteer/tasks/{id}/request-review`, `GET /api/volunteer/tasks/{id}/proof`)
  - Secure single-use 6-digit recipient acknowledgement codes (`SecureRandom`, BCrypt-hashed, `REQUIRES_NEW` attempt tracking, configurable 24h expiry, 5 failed attempts limit, 30s regeneration cooldown, 5 max generations, `Cache-Control: no-store`)
  - Coordinator delivery verification queue & review endpoints (`POST /api/coordinator/dispatch/{id}/acknowledgement-code`, `GET /api/coordinator/deliveries/pending`, `GET /api/coordinator/deliveries`, `GET /api/coordinator/deliveries/{dispatchId}`, `GET /api/coordinator/deliveries/{dispatchId}/evidence`, `PATCH /api/coordinator/deliveries/{dispatchId}/confirm`, `PATCH /api/coordinator/deliveries/{dispatchId}/reject`)
  - Authoritative transactional `FulfilmentService` atomically updating `DeliveryProof` (`VERIFIED`), `DispatchTask` (`CONFIRMED`), `Allocation` (`FULFILLED`), centralized `QuantityAccountingService` balances, and `AidNeed.status` (`PARTIALLY_FULFILLED` / `FULFILLED`; preserving `EXPIRED` if incomplete) under pessimistic row locks
  - Partner read-only verified contribution history (`GET /api/partner/contributions`) enforcing strict organization isolation and excluding unverified deliveries
  - React pages and components (`VerificationStatusBadge`, `CoordinatorDeliveriesList`, `CoordinatorDeliveryDetails`, `PartnerContributionsList`, extended `VolunteerTaskDetails`, `CoordinatorDispatchDetails`, `CoordinatorNeedDetails`, `PartnerAllocationDetails`, `QuantityProgressBar` fulfilment %, and role navigation)

Upcoming modules (not yet implemented): Role-Based Dashboards (Module 9), Reports and Analytics (Module 10), Notifications and Audit History (Module 11), and Final Integration and Testing (Module 12).

## Technology Stack & Versions

- **Backend:** Java 27 (`<java.version>17</java.version>`), Spring Boot `4.2.0` (Web MVC, Data JPA/Hibernate, Spring Security, Bean Validation), JJWT `0.12.6`, Lombok, `BCryptPasswordEncoder`, MySQL Connector/J, Maven Wrapper
- **Frontend:** React 19, Vite 6, React Router 7, Axios, Bootstrap 5, Recharts 2, Vitest + React Testing Library
- **Database:** MySQL 8.0 (`relieflink` schema; `relieflink_test` for isolated test runs)

## Resource Categories, Units & Lifecycle Rules (Modules 4 & 5)

- **Categories:** `FOOD`, `WATER`, `CLOTHING`, `SHELTER`, `HYGIENE`, `MEDICAL_SUPPLIES`, `OTHER`
- **Units:** `KG`, `LITRE` (fractional allowed); `PACKET`, `PIECE`, `KIT`, `BOX`, `UNIT` (whole integers only)
- **Offer Statuses:** `AVAILABLE` (shows `UPCOMING` badge in UI before `availableFrom`), `EXHAUSTED`, `EXPIRED`, `WITHDRAWN`
- **Availability Rules:** `availableFrom <= availableUntil` and `availableUntil` must be in the future; future `availableFrom` is allowed on publication, and matching excludes offers before `availableFrom` or at/after `availableUntil`.
- **Quantity Accounting (Centralized in Module 6):**
  - `activeReservedQuantity` = sum of `Allocation.allocatedQty` in `RESERVED`, `PROPOSED`, `CONFIRMED`, `DISPATCHED`, or unverified `DELIVERED`
  - `verifiedDeliveredQuantity` = sum of `Allocation.allocatedQty` in `FULFILLED` (or `DELIVERED` backed by confirmed `DeliveryProof` in Module 8)
  - `remainingAllocatableQuantity = max(0, totalQuantity - activeReservedQuantity - verifiedDeliveredQuantity)`
  - `remainingUnfulfilledQuantity = max(0, totalQuantity - verifiedDeliveredQuantity)` (`CANCELLED` allocations excluded; unverified dispatch `DELIVERED` does not count as verified delivered)

## API Endpoints

### Authentication & Health
- `GET /api/health`, `POST /api/auth/register`, `POST /api/auth/login`, `GET /api/auth/me`

### Partner Organization & Verification
- Partner (`ROLE_PARTNER`): `POST /api/partners`, `GET /api/partners/me`, `PUT /api/partners/me`, `POST /api/partners/me/resubmit`
- Coordinator (`ROLE_COORDINATOR`): `GET /api/coordinator/partners`, `GET /api/coordinator/partners/{id}`, `PATCH /api/coordinator/partners/{id}/approve`, `PATCH /api/coordinator/partners/{id}/reject`

### Community Needs (`ROLE_COORDINATOR`)
- `POST /api/coordinator/needs`, `GET /api/coordinator/needs`, `GET /api/coordinator/needs/{id}`, `PUT /api/coordinator/needs/{id}`, `PATCH /api/coordinator/needs/{id}/verify`, `PATCH /api/coordinator/needs/{id}/reject`, `PATCH /api/coordinator/needs/{id}/cancel`

### Resource Offers
- Partner (`ROLE_PARTNER`):
  - `POST /api/partner/offers` – Publish offer (requires `VERIFIED` partner organization, `201 Created`)
  - `GET /api/partner/offers` – Paginated/filtered list of owned offers (`404` if organization not yet registered)
  - `GET /api/partner/offers/{id}` – Owned offer details (`404` if missing or owned by another partner)
  - `PUT /api/partner/offers/{id}` – Update offer (requires `VERIFIED` org; locks category/unit/area and enforces `quantity >= committedQty` when commitments exist; blocks `EXPIRED`/`WITHDRAWN`/`EXHAUSTED`)
  - `PATCH /api/partner/offers/{id}/withdraw` – Withdraw offer with required `reason` (`409` if active commitments exist or already inactive)
- Coordinator (`ROLE_COORDINATOR`):
  - `GET /api/coordinator/offers` – Paginated/filtered discovery (defaults to `VERIFIED` org, `AVAILABLE`, active availability window, remaining quantity > 0; `includeInactive=true` or `status` filter exposes history)
  - `GET /api/coordinator/offers/{id}` – Read-only offer & authorized partner coordination details

### Resource Matching & Allocations (Module 6)
- Coordinator (`ROLE_COORDINATOR`):
  - `GET /api/coordinator/matching/needs` – Prioritized eligible needs (`OPEN` / `PARTIALLY_FULFILLED`, non-expired, remaining > 0)
  - `GET /api/coordinator/matching/needs/{needId}/offers` – Ranked compatible verified offers (same-area priority, full-coverage priority, earliest availability expiry)
  - `POST /api/coordinator/allocations` – Reserve quantity with pessimistic locking and `requestId` idempotency (`201 Created`)
  - `GET /api/coordinator/allocations` & `GET /api/coordinator/allocations/{id}` – Search, filter, inspect allocations and quantity snapshots
  - `PATCH /api/coordinator/allocations/{id}/cancel` – Cancel `RESERVED` allocation, release reservation, restore eligible `OfferStatus`
- Partner (`ROLE_PARTNER`):
  - `GET /api/partner/allocations` & `GET /api/partner/allocations/{id}` – Read-only organization-scoped allocation visibility & dispatch handover schedule without exposing sensitive beneficiary creator details

### Dispatch & Volunteer Management (Module 7)
- Coordinator (`ROLE_COORDINATOR`):
  - `GET /api/coordinator/dispatch/eligible-allocations` – Paginated `RESERVED` allocations ready for dispatch
  - `GET /api/coordinator/volunteers` & `GET /api/coordinator/volunteers/{id}` – Registered volunteers, workload counts, and active scheduled commitments
  - `POST /api/coordinator/dispatch` – Assign volunteer, validate pickup/delivery windows & volunteer overlap, transition allocation `RESERVED -> DISPATCHED` (`201 Created`)
  - `GET /api/coordinator/dispatch` & `GET /api/coordinator/dispatch/{id}` – Filter, sort, detect overdue tasks, inspect details and audit history
  - `PATCH /api/coordinator/dispatch/{id}/reassign` – Reassign before pickup (`ASSIGNED`/`ACCEPTED`/`DECLINED`), reset acceptance to `ASSIGNED`
  - `PATCH /api/coordinator/dispatch/{id}/reschedule` – Update pickup/delivery window before pickup; resets `ACCEPTED` to `ASSIGNED` on schedule change
  - `PATCH /api/coordinator/dispatch/{id}/cancel` – Cancel before pickup (`ASSIGNED`/`ACCEPTED`/`DECLINED`), returning allocation to `RESERVED`
  - `PATCH /api/coordinator/dispatch/{id}/replan` – Replan a `CANCELLED` dispatch whose allocation remains `RESERVED`
- Volunteer (`ROLE_VOLUNTEER`):
  - `GET /api/volunteer/tasks` & `GET /api/volunteer/tasks/{id}` – View assigned tasks and schedules
  - `PATCH /api/volunteer/tasks/{id}/accept` – Accept an `ASSIGNED` task (`ACCEPTED`)
  - `PATCH /api/volunteer/tasks/{id}/decline` – Decline an `ASSIGNED` task with required `reason` (`DECLINED`)

### Delivery & Verified Fulfilment (Module 8)
- Volunteer (`ROLE_VOLUNTEER`):
  - `PATCH /api/volunteer/tasks/{id}/pickup` – Confirm physical pickup (`ACCEPTED -> PICKED_UP`)
  - `PATCH /api/volunteer/tasks/{id}/deliver` – Record delivery (`PICKED_UP -> DELIVERED`, validates `reportedDeliveredQty == allocatedQty`, initializes `PENDING` `DeliveryProof`)
  - `POST /api/volunteer/tasks/{id}/discrepancy` – Report shortage/damage/recipient-unavailable discrepancy (sets discrepancy flags and moves verification to `UNDER_REVIEW`, blocking auto-verification via ack code)
  - `POST /api/volunteer/tasks/{id}/acknowledge` – Submit 6-digit recipient acknowledgement code; verifies BCrypt hash, enforces attempt/expiry limits, triggers atomic fulfilment
  - `POST /api/volunteer/tasks/{id}/proof` – Submit evidence URL/remarks or upload JPEG/PNG/PDF (`<= 5 MB`, stored outside web root in `APP_UPLOAD_DIR`) and transition to `UNDER_REVIEW`
  - `POST /api/volunteer/tasks/{id}/request-review` – Request coordinator manual review when recipient acknowledgement code is unavailable
  - `GET /api/volunteer/tasks/{id}/proof` – View verification status, review/rejection remarks, and audit metadata (never returns hashes or plaintext codes)
- Coordinator (`ROLE_COORDINATOR`):
  - `POST /api/coordinator/dispatch/{id}/acknowledgement-code` – Generate/regenerate 6-digit recipient acknowledgement code (`Cache-Control: no-store`, rate-limited)
  - `GET /api/coordinator/deliveries/pending`, `GET /api/coordinator/deliveries`, `GET /api/coordinator/deliveries/{dispatchId}` – Search, filter, and inspect deliveries and verification queues
  - `GET /api/coordinator/deliveries/{dispatchId}/evidence` – Stream uploaded evidence file (with `nosniff`) or return external evidence URL reference
  - `PATCH /api/coordinator/deliveries/{dispatchId}/confirm` – Manually confirm `DELIVERED` task (`UNDER_REVIEW` -> `VERIFIED`, `CONFIRMED`, `FULFILLED`)
  - `PATCH /api/coordinator/deliveries/{dispatchId}/reject` – Reject insufficient/invalid evidence (`-> REJECTED`) while keeping `DispatchTask` `DELIVERED` and resource reservation intact for resubmission
- Partner (`ROLE_PARTNER`):
  - `GET /api/partner/contributions` – Organization-scoped verified contribution history (`CONFIRMED` / `FULFILLED` deliveries only; unverified deliveries excluded)

**Concurrency & Accounting Guarantees:** `FulfilmentService` acquires pessimistic row locks (`AidNeed` -> `ResourceOffer` -> `Allocation` -> `DispatchTask` -> `DeliveryProof`) in deterministic lock order, prevents double-fulfilment via optimistic `@Version` + DB status checks, and updates `AidNeed.status` (`PARTIALLY_FULFILLED` / `FULFILLED`, or retains `EXPIRED` when incomplete).

**Known Scope Limitations & Module 9 Dependencies:** Evidence file uploads use local filesystem storage (`uploads/delivery-proofs`, excluded from Git) rather than external object storage. Role-based dashboard KPIs, analytics charts, and notification centers remain reserved for Modules 9–11.

## MySQL Configuration & Environment Variables

Ensure both schemas exist in MySQL:

```sql
CREATE DATABASE IF NOT EXISTS relieflink;
CREATE DATABASE IF NOT EXISTS relieflink_test;
```

If upgrading an existing Module 1 `relieflink` database (where `status` columns were originally generated as MySQL `ENUM`s and `acknowledgement_code_hash` was `NOT NULL`), widen the columns non-destructively so all Module 4–8 workflows work cleanly:

```sql
ALTER TABLE aid_needs MODIFY COLUMN status VARCHAR(30) NOT NULL;
ALTER TABLE resource_offers MODIFY COLUMN status VARCHAR(30) NOT NULL;
ALTER TABLE allocations MODIFY COLUMN status VARCHAR(30) NOT NULL;
ALTER TABLE dispatch_tasks MODIFY COLUMN status VARCHAR(30) NOT NULL;
ALTER TABLE delivery_proofs MODIFY COLUMN acknowledgement_code_hash VARCHAR(255) NULL;
```

Required environment variables (see [.env.example](.env.example)):
- `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `JWT_SECRET`, `JWT_EXPIRATION_MS`, `SPRING_PROFILES_ACTIVE`, `CORS_ALLOWED_ORIGINS`
- `NEED_EXPIRY_CHECK_INTERVAL_MS` (default `60000`), `OFFER_EXPIRY_CHECK_INTERVAL_MS` (default `60000`)
- `APP_UPLOAD_DIR` (default `uploads/delivery-proofs`), `ACK_CODE_EXPIRATION_HOURS` (`24`), `ACK_CODE_MAX_ATTEMPTS` (`5`), `ACK_CODE_REGEN_COOLDOWN_SECONDS` (`30`), `ACK_CODE_MAX_GENERATIONS` (`5`)
- `COORDINATOR_NAME`, `COORDINATOR_EMAIL`, `COORDINATOR_PASSWORD` (`dev` profile only)
- Frontend ([frontend/.env.example](frontend/.env.example)): `VITE_API_BASE_URL`

## Setup, Startup & Testing Instructions

```powershell
# Run all backend integration tests against isolated relieflink_test DB
.\mvnw.cmd clean test

# Start Spring Boot backend
.\mvnw.cmd spring-boot:run

# Frontend tests and production build (inside frontend/)
npm install
npm test
npm run dev
npm run build
```
