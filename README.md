# ReliefLink

ReliefLink is a full-stack Disaster Resource Coordination platform that connects partner organizations, field coordinators, and volunteers to coordinate verified community needs, resource offers, allocations, and field deliveries.

> **Disclaimer:** ReliefLink is intended for non-emergency humanitarian resource coordination and is not a replacement for official emergency services. Immediate threats to life or safety must be directed to official emergency services.

## Current Implementation Status

- **Module 1 – Project Foundation:** Completed
- **Module 2 – Authentication and Authorization:** Completed
- **Module 3 – Partner Organization Management:** Completed
- **Module 4 – Community Needs Management:** Completed
- **Module 5 – Resource Offer Management:** Completed
  - Verified-partner enforcement (`PartnerVerificationService.requireVerifiedPartner`) for offer publication and updates
  - Partner resource offer CRUD, quantity accounting (`remaining = total - reserved - delivered`), commitment-safe updates, and withdrawal (`POST /api/partner/offers`, `GET /api/partner/offers`, `GET /api/partner/offers/{id}`, `PUT /api/partner/offers/{id}`, `PATCH /api/partner/offers/{id}/withdraw`)
  - Coordinator offer discovery & history filtering (`GET /api/coordinator/offers`, `GET /api/coordinator/offers/{id}`)
  - Scheduled offer expiry (`ResourceOfferExpiryService`) and matching eligibility gate (`ResourceOfferService.requireEligibleOffer` / `isOfferEligibleForMatching`)
  - React pages (`/partner/offers`, `/partner/offers/create`, `/partner/offers/:id`, `/partner/offers/:id/edit`, `/coordinator/offers`, `/coordinator/offers/:id`)

Upcoming modules (not yet implemented): Resource Matching and Allocation (Module 6), Dispatch and Volunteer Management (Module 7), Delivery and Verified Fulfilment (Module 8), Role-Based Dashboards (Module 9), Reports and Analytics (Module 10), Notifications and Audit History (Module 11), and Final Integration and Testing (Module 12).

## Technology Stack & Versions

- **Backend:** Java 27 (`<java.version>17</java.version>`), Spring Boot `4.2.0` (Web MVC, Data JPA/Hibernate, Spring Security, Bean Validation), JJWT `0.12.6`, Lombok, `BCryptPasswordEncoder`, MySQL Connector/J, Maven Wrapper
- **Frontend:** React 19, Vite 6, React Router 7, Axios, Bootstrap 5, Recharts 2, Vitest + React Testing Library
- **Database:** MySQL 8.0 (`relieflink` schema; `relieflink_test` for isolated test runs)

## Resource Categories, Units & Lifecycle Rules (Modules 4 & 5)

- **Categories:** `FOOD`, `WATER`, `CLOTHING`, `SHELTER`, `HYGIENE`, `MEDICAL_SUPPLIES`, `OTHER`
- **Units:** `KG`, `LITRE` (fractional allowed); `PACKET`, `PIECE`, `KIT`, `BOX`, `UNIT` (whole integers only)
- **Offer Statuses:** `AVAILABLE` (shows `UPCOMING` badge in UI before `availableFrom`), `EXHAUSTED`, `EXPIRED`, `WITHDRAWN`
- **Availability Rules:** `availableFrom <= availableUntil` and `availableUntil` must be in the future; future `availableFrom` is allowed on publication, and matching excludes offers before `availableFrom` or at/after `availableUntil`.
- **Quantity Accounting:**
  - `reservedQuantity` = sum of `Allocation.allocatedQty` in `PROPOSED`, `CONFIRMED`, or `DISPATCHED`
  - `deliveredQuantity` = sum of `Allocation.allocatedQty` in `DELIVERED`
  - `remainingQuantity = max(0, totalOfferedQuantity - reservedQuantity - deliveredQuantity)` (`CANCELLED` allocations excluded; `DELIVERED` never double-counted)
- **Dependencies Reserved for Module 6:** Creating `Allocation` records, matching verified needs to eligible offers, and transitioning offers to `EXHAUSTED` when remaining quantity reaches zero will be implemented in Module 6.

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
