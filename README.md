# ReliefLink

ReliefLink is a full-stack Disaster Resource Coordination platform that connects partner organizations, field coordinators, and volunteers to coordinate verified community needs, resource offers, allocations, and field deliveries.

> **Disclaimer:** ReliefLink is intended for non-emergency humanitarian resource coordination and is not a replacement for official emergency services.

## Current Implementation Status

- **Module 1 – Project Foundation:** Completed
  - Spring Boot layered package structure (`com.relieflink`), 8 core JPA entities, 8 repositories, MySQL environment configuration, `GlobalExceptionHandler`, `GET /api/health`, and React + Vite foundation.
- **Module 2 – Authentication and Authorization:** Completed
  - User registration (`POST /api/auth/register` for `PARTNER` and `VOLUNTEER`), login (`POST /api/auth/login`), current user profile (`GET /api/auth/me`), JWT authentication, BCrypt password hashing, dev coordinator provisioning (`DataInitializer`), and React `AuthContext` + protected routes.
- **Module 3 – Partner Organization Management:** Completed
  - Partner organization registration (`POST /api/partners`), profile view/update (`GET /api/partners/me`, `PUT /api/partners/me`), rejected application resubmission (`POST /api/partners/me/resubmit`), coordinator search/filter/sort/paginated listing (`GET /api/coordinator/partners`), organization details & audit history (`GET /api/coordinator/partners/{id}`), coordinator approval/rejection (`PATCH /api/coordinator/partners/{id}/approve` and `/reject`), reusable verification gate (`PartnerVerificationService.requireVerifiedPartner`), and React pages (`/partner/organization`, `/partner/organization/register`, `/coordinator/partners`, `/coordinator/partners/:id`).

Upcoming modules (not yet implemented): Community Needs Management (Module 4), Resource Offer Management (Module 5), Resource Matching & Allocation (Module 6), Dispatch & Volunteer Management (Module 7), Delivery & Verified Fulfilment (Module 8), Role-Based Dashboards (Module 9), Reports & Analytics (Module 10), Notifications & Audit History (Module 11), and Final Integration & Testing (Module 12).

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

1. `COORDINATOR` – Field Coordinator
   - Provisioned securely (never via public registration).
   - Views, searches, filters, approves, and rejects partner organizations with audit history.
2. `PARTNER` – Partner Organization
   - Registers one organization per account (`PENDING` by default), views/updates permitted profile fields, and corrects/resubmits rejected applications.
   - Cannot self-verify or publish resource offers until `VERIFIED`.
3. `VOLUNTEER` – Field Volunteer
   - Denied access to all partner organization registration, management, and verification APIs/pages.

## Partner Organization Management Workflow & Rules

### Organization Types
`NGO`, `Community Organization`, `Government Organization`, `Educational Institution`, `Healthcare Organization`, `Private Organization`, `Other`.

### Verification Statuses & Transitions
- `PENDING` – Default on registration and after resubmission.
- `VERIFIED` – Approved by a coordinator (eligible to publish resource offers in Module 5).
- `REJECTED` – Rejected by a coordinator with a required reason (`verificationRemarks`).

Allowed transitions:
- New registration → `PENDING`
- `PENDING` → `VERIFIED` (coordinator approval)
- `PENDING` → `REJECTED` (coordinator rejection with reason)
- `REJECTED` → `PENDING` (partner resubmission)

### Profile Update Rules
- `PENDING` and `REJECTED`: partners may edit `name`, `type`, `contactPerson`, `contactNumber`, and `serviceArea` (preserving current status until explicit resubmission).
- `VERIFIED`: partners may update `contactPerson` and `contactNumber` only; identity fields (`name`, `type`, `serviceArea`) are locked (`409 Conflict` if changed).

## API Endpoints

### Authentication & Health
- `GET /api/health` – Public availability check
- `POST /api/auth/register` – Public `PARTNER` / `VOLUNTEER` registration (`201 Created`, `403` for `COORDINATOR`, `409` for duplicate email)
- `POST /api/auth/login` – Public login returning JWT `AuthResponse` (`200 OK`, `401` on invalid credentials)
- `GET /api/auth/me` – Authenticated user profile (`200 OK`)

### Partner Organization (Role: `PARTNER`)
- `POST /api/partners` – Register partner organization (`201 Created`, `409` if already registered)
- `GET /api/partners/me` – Get authenticated partner's organization (`200 OK`, `404` if not yet registered)
- `PUT /api/partners/me` – Update permitted organization profile fields (`200 OK`, `409` if modifying locked `VERIFIED` identity fields)
- `POST /api/partners/me/resubmit` – Resubmit `REJECTED` organization to `PENDING` (`200 OK`, `409` if not `REJECTED`)

### Coordinator Verification (Role: `COORDINATOR`)
- `GET /api/coordinator/partners` – Paginated/filtered list (`search`, `type`, `area`, `status`, `page`, `size`, `sort`)
- `GET /api/coordinator/partners/{id}` – Organization details, responsible coordinator, and audit history (`200 OK`, `404` if missing)
- `PATCH /api/coordinator/partners/{id}/approve` – Approve `PENDING` organization with optional `remarks` (`200 OK`, `409` on invalid state or concurrent modification)
- `PATCH /api/coordinator/partners/{id}/reject` – Reject `PENDING` organization with required `reason` (`200 OK`, `400` if blank reason, `409` on invalid state or concurrent modification)

### Frontend Routes
- Public: `/`, `/login`, `/register`, `/unauthorized`
- Partner: `/partner/dashboard`, `/partner/organization`, `/partner/organization/register`
- Coordinator: `/coordinator/dashboard`, `/coordinator/partners`, `/coordinator/partners/:id`
- Volunteer: `/volunteer/dashboard`

## MySQL Configuration & Environment Variables

Ensure both schemas exist in MySQL:

```sql
CREATE DATABASE IF NOT EXISTS relieflink;
CREATE DATABASE IF NOT EXISTS relieflink_test;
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
| `COORDINATOR_NAME` | Dev-only coordinator display name (`dev` profile) |
| `COORDINATOR_EMAIL` | Dev-only coordinator email (`dev` profile) |
| `COORDINATOR_PASSWORD` | Dev-only coordinator password (`dev` profile, 8–72 bytes) |

Frontend ([frontend/.env.example](frontend/.env.example)):
- `VITE_API_BASE_URL` – Backend API base URL (default `http://localhost:8080`)

## Setup, Startup & Testing Instructions

### Backend

From `ReliefLink_Project`:

```powershell
# Run backend tests (Auth, DataInitializer, Partner Organization & Health) against isolated relieflink_test DB
.\mvnw.cmd clean test

# Start the Spring Boot backend
.\mvnw.cmd spring-boot:run
```

### Frontend

From `ReliefLink_Project/frontend`:

```powershell
npm install
npm test
npm run dev
npm run build
```
