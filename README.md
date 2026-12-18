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
  - Centralized `QuantityAccountingService` (`BigDecimal`) distinguishing required/offered totals, active reservations (`RESERVED`, `PROPOSED`, `CONFIRMED`, `DISPATCHED`, or unverified `DELIVERED`), verified delivered quantities (`FULFILLED` or confirmed `DeliveryProof`), remaining allocatable/unfulfilled balances, and derived indicators (`NOT_ALLOCATED`, `PARTIALLY_ALLOCATED`, `FULLY_ALLOCATED`)
  - Deterministic rule-based `ResourceMatchingService` (exact category & unit matching, same-area priority, full-coverage priority, earliest availability expiry, largest usable quantity; urgency priority `CRITICAL -> LOW` + earliest validity deadline)
  - Concurrency-safe `AllocationService` using MySQL `PESSIMISTIC_WRITE` locking (`AidNeed` -> `ResourceOffer`), optional `requestId` idempotency, partial/multi-offer/multi-need allocation, `RESERVED -> CANCELLED` with reservation release, automatic `ResourceOffer.status` transitions (`PARTIALLY_ALLOCATED`, `EXHAUSTED`, restored `AVAILABLE`), and transactional audit history (`ALLOCATION_CREATED`, `ALLOCATION_CANCELLED`, `RESERVATION_RELEASED`)
  - Coordinator & Partner APIs (`/api/coordinator/matching/**`, `/api/coordinator/allocations/**`, `/api/partner/allocations/**`)
  - React pages (`/coordinator/matching`, `/coordinator/matching/:needId`, `/coordinator/allocations`, `/coordinator/allocations/:id`, `/partner/allocations`, `/partner/allocations/:id`) and `QuantityProgressBar` visualizations

Upcoming modules (not yet implemented): Dispatch and Volunteer Management (Module 7), Delivery and Verified Fulfilment (Module 8), Role-Based Dashboards (Module 9), Reports and Analytics (Module 10), Notifications and Audit History (Module 11), and Final Integration and Testing (Module 12).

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
  - `GET /api/partner/allocations` & `GET /api/partner/allocations/{id}` – Read-only organization-scoped allocation visibility without exposing sensitive beneficiary creator details

## MySQL Configuration & Environment Variables

Ensure both schemas exist in MySQL:

```sql
CREATE DATABASE IF NOT EXISTS relieflink;
CREATE DATABASE IF NOT EXISTS relieflink_test;
```

If upgrading an existing Module 1 `relieflink` database (where `status` columns were originally generated as MySQL `ENUM`s), widen the status columns non-destructively so all Module 4 & 5 statuses are accepted:

```sql
ALTER TABLE aid_needs MODIFY COLUMN status VARCHAR(30) NOT NULL;
ALTER TABLE resource_offers MODIFY COLUMN status VARCHAR(30) NOT NULL;
ALTER TABLE allocations MODIFY COLUMN status VARCHAR(30) NOT NULL;
```

Required environment variables (see [.env.example](.env.example)):
- `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `JWT_SECRET`, `JWT_EXPIRATION_MS`, `SPRING_PROFILES_ACTIVE`, `CORS_ALLOWED_ORIGINS`
- `NEED_EXPIRY_CHECK_INTERVAL_MS` (default `60000`), `OFFER_EXPIRY_CHECK_INTERVAL_MS` (default `60000`)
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
