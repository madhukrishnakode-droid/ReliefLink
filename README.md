# ReliefLink

ReliefLink is a full-stack Disaster Resource Coordination platform that connects partner organizations, field coordinators, and volunteers to coordinate verified community needs, resource offers, allocations, and field deliveries.

> **Disclaimer:** ReliefLink is intended for non-emergency humanitarian resource coordination and is not a replacement for official emergency services. Immediate threats to life or safety must be directed to official emergency services.

## Current Implementation Status

- **Module 1 – Project Foundation:** Completed
  - Spring Boot layered package structure (`com.relieflink`), 8 core JPA entities, 8 repositories, MySQL environment configuration, `GlobalExceptionHandler`, `GET /api/health`, and React + Vite foundation.
- **Module 2 – Authentication and Authorization:** Completed
  - User registration (`POST /api/auth/register` for `PARTNER` and `VOLUNTEER`), login (`POST /api/auth/login`), current user profile (`GET /api/auth/me`), JWT authentication, BCrypt password hashing, dev coordinator provisioning (`DataInitializer`), and React `AuthContext` + protected routes.
- **Module 3 – Partner Organization Management:** Completed
  - Partner organization registration, profile updates, rejected resubmission, coordinator search/filter/sort/pagination, approval/rejection with audit history, `PartnerVerificationService.requireVerifiedPartner`, and React pages.
- **Module 4 – Community Needs Management:** Completed
  - Coordinator need registration (`POST /api/coordinator/needs`, defaulting to `PENDING`), search/filtering/urgency priority sorting/pagination (`GET /api/coordinator/needs`), detail view (`GET /api/coordinator/needs/{id}`), status-aware updates (`PUT /api/coordinator/needs/{id}`), verification/rejection/cancellation (`PATCH .../verify`, `.../reject`, `.../cancel`), scheduled expiry (`NeedExpiryService`), matching eligibility gate (`NeedVerificationService.requireEligibleNeed` / `isEligibleForMatching`), and React pages (`/coordinator/needs`, `/coordinator/needs/create`, `/coordinator/needs/:id`, `/coordinator/needs/:id/edit`).

Upcoming modules (not yet implemented): Resource Offer Management (Module 5), Resource Matching & Allocation (Module 6), Dispatch & Volunteer Management (Module 7), Delivery & Verified Fulfilment (Module 8), Role-Based Dashboards (Module 9), Reports & Analytics (Module 10), Notifications & Audit History (Module 11), and Final Integration & Testing (Module 12).

## Technology Stack & Versions

### Backend
- **Java:** 27 (`27.0.1.1` runtime; `<java.version>17</java.version>` compiler release)
- **Spring Boot:** `4.2.0` (`spring-boot-starter-webmvc`, `spring-boot-starter-data-jpa`, `spring-boot-starter-security`, `spring-boot-starter-validation`, `spring-boot-devtools`)
- **JWT:** `io.jsonwebtoken:jjwt-*` `0.12.6`
- **Utilities:** Lombok, `BCryptPasswordEncoder`
- **Database Driver:** MySQL Connector/J
- **Build Tool:** Maven Wrapper (`mvnw` / `mvnw.cmd`)

### Frontend
- **React:** `19.x` (`^19.0.0`)
- **Vite:** `6.x` (`^6.2.0`)
- **React Router:** `react-router-dom` (`^7.4.0`)
- **HTTP Client:** Axios (`^1.8.4`)
- **UI & Charts:** Bootstrap (`^5.3.3`), Recharts (`^2.15.1`)
- **Testing:** Vitest, React Testing Library, jsdom

### Database
- **MySQL:** `8.0` (`relieflink` schema; `relieflink_test` for isolated test runs)

## User Roles & Permissions

1. `COORDINATOR` – Field Coordinator (provisioned securely; manages partner verification and community needs)
2. `PARTNER` – Partner Organization (registers/manages own organization profile; cannot manage community needs)
3. `VOLUNTEER` – Field Volunteer (cannot access partner or community needs management APIs/pages)

## Community Needs Management Rules

### Resource Categories
`FOOD`, `WATER`, `CLOTHING`, `SHELTER`, `HYGIENE`, `MEDICAL_SUPPLIES`, `OTHER`

### Measurement Units
- Fractional quantities allowed: `KG`, `LITRE`
- Whole-integer quantities only: `PACKET`, `PIECE`, `KIT`, `BOX`, `UNIT`

### Urgency Levels & Household Size Bands
- **Urgency Levels:** `LOW`, `MEDIUM`, `HIGH`, `CRITICAL` (sorted by priority order, not alphabetically)
- **Household Size Bands:** `1-2`, `3-5`, `6-10`, `11+`, `NOT_SPECIFIED` (no beneficiary personal identities or exact addresses collected)

### Need Lifecycle Statuses & Transitions
- `PENDING` – Newly created; awaits explicit coordinator verification.
- `OPEN` – Verified by coordinator; eligible for future resource matching while `validUntil` is in the future and remaining quantity > 0.
- `REJECTED` – Rejected by coordinator with required reason (`PENDING → REJECTED`).
- `PARTIALLY_FULFILLED` / `FULFILLED` – Reserved for verified delivery updates in Module 8.
- `CANCELLED` – Cancelled with reason (`PENDING → CANCELLED`, or `OPEN → CANCELLED` only when no active allocations/dispatches exist).
- `EXPIRED` – Automated transition (`NeedExpiryService`) for `PENDING`, `OPEN`, or `PARTIALLY_FULFILLED` needs once `validUntil` has passed; records a system-actor `NEED_EXPIRED` audit event (`actor = null`) idempotently and never expires `FULFILLED`, `REJECTED`, or `CANCELLED` needs.

## API Endpoints

### Authentication & Health
- `GET /api/health` – Public availability check
- `POST /api/auth/register` – Public `PARTNER` / `VOLUNTEER` registration (`201 Created`)
- `POST /api/auth/login` – Public login returning JWT `AuthResponse` (`200 OK`)
- `GET /api/auth/me` – Authenticated user profile (`200 OK`)

### Partner Organization (`ROLE_PARTNER` & `ROLE_COORDINATOR`)
- `POST /api/partners`, `GET /api/partners/me`, `PUT /api/partners/me`, `POST /api/partners/me/resubmit`
- `GET /api/coordinator/partners`, `GET /api/coordinator/partners/{id}`, `PATCH /api/coordinator/partners/{id}/approve`, `PATCH /api/coordinator/partners/{id}/reject`

### Community Needs (`ROLE_COORDINATOR`)
- `POST /api/coordinator/needs` – Create community need (`201 Created`, status `PENDING`, requires future `validUntil`)
- `GET /api/coordinator/needs` – Search/filter/sort/paginate (`search`, `category`, `urgency`, `status`, `area`, `from`, `to`, `page`, `size`, `sort`)
- `GET /api/coordinator/needs/{id}` – Detailed need view including allocation totals and audit history (`200 OK`, `404` if missing)
- `PUT /api/coordinator/needs/{id}` – Update need (`PENDING`: full edit; `OPEN`: urgency, householdSizeBand, description only; `PARTIALLY_FULFILLED`: householdSizeBand, description only; terminal statuses locked with `409 Conflict`)
- `PATCH /api/coordinator/needs/{id}/verify` – Verify `PENDING` need to `OPEN` with optional `remarks` (`200 OK`, `409` if expired or non-`PENDING`)
- `PATCH /api/coordinator/needs/{id}/reject` – Reject `PENDING` need with required `reason` (`200 OK`, `400` if blank, `409` if non-`PENDING`)
- `PATCH /api/coordinator/needs/{id}/cancel` – Cancel eligible `PENDING` or `OPEN` need with required `reason` (`200 OK`, `409` if active allocations exist or status ineligible)

### Frontend Routes
- Public: `/`, `/login`, `/register`, `/unauthorized`
- Partner: `/partner/dashboard`, `/partner/organization`, `/partner/organization/register`
- Coordinator: `/coordinator/dashboard`, `/coordinator/partners`, `/coordinator/partners/:id`, `/coordinator/needs`, `/coordinator/needs/create`, `/coordinator/needs/:id`, `/coordinator/needs/:id/edit`
- Volunteer: `/volunteer/dashboard`

## MySQL Configuration & Environment Variables

Ensure both schemas exist in MySQL:

```sql
CREATE DATABASE IF NOT EXISTS relieflink;
CREATE DATABASE IF NOT EXISTS relieflink_test;
```

If upgrading an existing `relieflink` database created in Module 1 (where `aid_needs.status` was originally generated as a MySQL `ENUM`), run the non-destructive migration once so all Module 4 lifecycle statuses (`PENDING`, `REJECTED`, `PARTIALLY_FULFILLED`, etc.) are accepted:

```sql
ALTER TABLE aid_needs MODIFY COLUMN status VARCHAR(30) NOT NULL;
```

Use [.env.example](.env.example) as a reference (never commit real secrets):

| Variable | Description |
|---|---|
| `DB_URL` | JDBC URL for MySQL `relieflink` database |
| `DB_USERNAME` | MySQL username |
| `DB_PASSWORD` | MySQL password |
| `JWT_SECRET` | Secret key (>= 32 bytes) for JWT HMAC signing |
| `JWT_EXPIRATION_MS` | Token lifetime in milliseconds (default `86400000`) |
| `SPRING_PROFILES_ACTIVE` | Active Spring profile (`dev` enables Hibernate `ddl-auto=update` and dev coordinator seeding) |
| `CORS_ALLOWED_ORIGINS` | Comma-separated allowed frontend origins (default `http://localhost:5173`) |
| `NEED_EXPIRY_CHECK_INTERVAL_MS` | Scheduled need expiry interval in ms (default `60000`) |
| `COORDINATOR_NAME` / `COORDINATOR_EMAIL` / `COORDINATOR_PASSWORD` | Dev-only coordinator provisioning (`dev` profile) |

Frontend ([frontend/.env.example](frontend/.env.example)):
- `VITE_API_BASE_URL` – Backend API base URL (default `http://localhost:8080`)

## Setup, Startup & Testing Instructions

```powershell
# Backend tests (Auth, DataInitializer, Partner Organization, Community Needs & Health)
.\mvnw.cmd clean test

# Start Spring Boot backend
.\mvnw.cmd spring-boot:run

# Frontend tests and production build (inside frontend/)
npm install
npm test
npm run dev
npm run build
```
