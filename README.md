# ReliefLink

ReliefLink is a full-stack non-emergency Disaster Resource Coordination platform connecting **partner organizations**, **field coordinators**, and **volunteers** to register and verify community resource needs, publish available partner offers, match and reserve quantities without over-allocation, coordinate dispatch pickups and deliveries, verify fulfilment, inspect role-based dashboards and analytical reports, and maintain persistent notifications and audit history.

> **Non-Emergency Safety Notice:** ReliefLink is intended for non-emergency humanitarian resource coordination and is **not** a replacement for official emergency services. Immediate threats to life or safety must always be directed to official emergency services.

---

## 1. Problem Statement & Proposed Solution

During non-emergency humanitarian recovery, resource coordination frequently breaks down across fragmented spreadsheets: partner contributions lack verification, requests risk double-allocation across teams, unverified physical drop-offs inflate delivery numbers, and coordinators lack category/area visibility.

ReliefLink addresses these gaps through:
- **Verified Onboarding & Eligibility:** Partner organizations (`PENDING -> VERIFIED | REJECTED`) require Administrator verification, while community needs (`PENDING -> OPEN | REJECTED`) require Field Coordinator verification before entering area-scoped matching.
- **Role Separation & Service-Area Scoping:** `ADMIN` governs users, Field Coordinator accounts/areas, partner verification, system-wide reports, and immutable audit history; `COORDINATOR` (*Field Coordinator* in UI) operates strictly within their `assignedAreas`.
- **Deterministic Matching & Acid-Safe Allocation:** Rule-based matching filters compatible `category`, exact `unit`, active `[availableFrom, availableUntil)` windows, and prioritizes same-area and full coverage under `READ_COMMITTED` + pessimistic row locking (`AidNeed -> ResourceOffer`).
- **Verified Fulfilment Accounting:** Reporting physical delivery (`DELIVERED`) does **not** credit fulfilment until a 6-digit recipient acknowledgement code (`BCrypt`-hashed, attempt/expiry bounded) or manual coordinator evidence review confirms delivery (`CONFIRMED`, `FULFILLED`).
- **Operational Visibility:** Live database-driven dashboards, 12 analytical reports with formula-safe CSV exports, role-scoped in-app notifications + scheduled reminders, and immutable coordinator audit history.

---

## 2. Module Implementation Status (Modules 1–12)

| Module | Name | Status |
|---|---|---|
| 1 | Project Foundation | Completed |
| 2 | Authentication and Authorization | Completed |
| 3 | Partner Organization Management | Completed |
| 4 | Community Needs Management | Completed |
| 5 | Resource Offer Management | Completed |
| 6 | Resource Matching and Allocation | Completed |
| 7 | Dispatch and Volunteer Management | Completed |
| 8 | Delivery and Verified Fulfilment | Completed |
| 9 | Role-Based Dashboards | Completed |
| 10 | Reports and Analytics | Completed |
| 11 | Notifications and Audit History | Completed |
| 12 | Final Integration and Testing | Completed (with live browser check documented below) |
| 13 | Admin Role Separation & UI/UX Simplification | Completed (4 roles, area isolation, unified sidebar shell) |

---

## 3. User Roles (4 Roles)

1. **`ADMIN` (Administrator):** Governs user activation/deactivation, creates Field Coordinator accounts and assigns `assignedAreas`, approves/rejects/reviews Partner Organizations (`/api/admin/partners/**`), views system-wide dashboards and reports (`/api/admin/dashboard`, `/api/admin/reports/**`), and exports centralized audit history (`/api/admin/audit/**`). Provisioned via `ADMIN_NAME`, `ADMIN_EMAIL`, `ADMIN_PASSWORD` (no public registration).
2. **`COORDINATOR` (Field Coordinator in UI):** Scoped strictly to their `assignedAreas` — registers/verifies/cancels community needs, matches compatible offers (and reads `VERIFIED` partner profiles read-only via `/api/coordinator/partners`), creates/cancels allocations, assigns/reschedules/cancels dispatches, generates acknowledgement codes, confirms/rejects delivery proofs, and monitors area-scoped dashboards and `/api/reports/**`. Cannot register publicly.
3. **`PARTNER` (Partner Organization):** Registers one organization profile, updates/resubmits rejected profiles, publishes/updates/withdraws resource offers once verified, views own allocations, contributions, dashboards, and partner reports.
4. **`VOLUNTEER` (Volunteer):** Accepts/declines assigned dispatch tasks, confirms pickup, records physical delivery and discrepancies, submits recipient acknowledgement codes or delivery evidence, and tracks personal dashboard, 6-step task execution, and completed delivery history (`/volunteer/history`).

---

## 4. Technology Stack & Verified Versions

- **Java:** Java `27.0.1.1` (`pom.xml` `<java.version>17</java.version>`)
- **Backend:** Spring Boot `4.2.0` (`spring-boot-starter-webmvc`, `data-jpa`/Hibernate ORM `7.4.15.Final`, `security`, `validation`, `devtools`), JJWT `0.12.6`, `BCryptPasswordEncoder`, Lombok, MySQL Connector/J, Maven Wrapper (`./mvnw`)
- **Database:** MySQL `8.0.46` (`relieflink` schema; `relieflink_test` for isolated integration tests)
- **Frontend:** Node.js `v22.16.0`, npm `10.9.2`, React `19.0.0`, Vite `6.2.0`, React Router `7.4.0`, Axios `1.8.4`, Bootstrap `5.3.3`, Recharts `2.15.1`, Vitest `5.1.2` + React Testing Library `16.3.3`

---

## 5. System Architecture & Database Relationships

Detailed architecture, full REST API contracts, traceability matrix, and demonstration guide are available in [docs/ARCHITECTURE_API_AND_DEMO.md](docs/ARCHITECTURE_API_AND_DEMO.md).

```mermaid
flowchart LR
    Frontend["React 19 + Vite Frontend (Port 5173)"] -->|Bearer JWT + JSON| Security["Spring Security + JwtAuthenticationFilter"]
    Security --> Controllers["27 REST Controllers (com.relieflink.controllers)"]
    Controllers --> Services["Business, Accounting, Dashboard, Report, Notification & Audit Services"]
    Services --> Repos["9 Spring Data JPA Repositories"]
    Repos --> MySQL[("MySQL 8.0 (relieflink)")]
```

```mermaid
erDiagram
    USERS ||--o| PARTNER_ORGANIZATIONS : "owns (1:1 PARTNER)"
    USERS ||--o{ AID_NEEDS : "creates / verifies"
    PARTNER_ORGANIZATIONS ||--o{ RESOURCE_OFFERS : "publishes"
    AID_NEEDS ||--o{ ALLOCATIONS : "receives"
    RESOURCE_OFFERS ||--o{ ALLOCATIONS : "supplies"
    ALLOCATIONS ||--o| DISPATCH_TASKS : "dispatched via"
    USERS ||--o{ DISPATCH_TASKS : "assigned volunteer"
    DISPATCH_TASKS ||--o| DELIVERY_PROOFS : "verified by"
    USERS ||--o{ NOTIFICATIONS : "receives"
    USERS |o--o{ AUDIT_EVENTS : "actor (nullable for SYSTEM)"
```

---

## 6. Project Folder Structure

### Backend (`src/main/java/com/relieflink/`)
- `ReliefLinkApplication.java` — Spring Boot entrypoint
- `config/` — `AppConfig` (CORS, `@EnableScheduling`, `Clock` bean), `DataInitializer` (dev-only Admin & optional Field Coordinator seeding)
- `controllers/` — `AuthController`, `HealthController`, `RoleAccessController`, `AdminController`, `AdminPartnerController`, `AdminReportController`, `AdminAuditController`, `CoordinatorPartnerController` (verified read-only), `PartnerProfileController`, `AidNeedController`, `CoordinatorOfferController`, `PartnerOfferController`, `ResourceMatchingController`, `CoordinatorAllocationController`, `PartnerAllocationController`, `CoordinatorDispatchController`, `CoordinatorVolunteerController`, `VolunteerTaskController`, `CoordinatorDeliveryController`, `VolunteerDeliveryController`, `PartnerContributionController`, `CoordinatorDashboardController`, `PartnerDashboardController`, `VolunteerDashboardController`, `ReportController`, `PartnerReportController`, `NotificationController`
- `dto/`, `exceptions/` (`GlobalExceptionHandler`), `models/` (including `CoordinatorAreaSupport` for service-area enforcement), `repos/`, `security/` (`SecurityConfig`, `JwtService`, `JwtAuthenticationFilter`, `CustomUserDetailsService`), `services/`

### Frontend (`frontend/src/`)
- `api/` — `axiosInstance.js`, `axiosClient.js`, and role/module API clients (`admin`, `auth`, `partner`, `need`, `offer`, `matching`, `allocation`, `dispatch`, `volunteer`, `delivery`, `dashboard`, `report`, `notification`, `audit`, `health`)
- `components/` — `layout/` (`AuthenticatedLayout`, collapsible dark-teal `Sidebar`, `TopHeader` profile menu + `NotificationBell`, `WorkspaceTabs`), `Navbar` (public pages), `ConfirmModal`, status/badge helpers, `reports/`, `notifications/NotificationBell.jsx`
- `context/` — `AuthContext.jsx`, `NotificationContext.jsx`
- `layouts/` — `MainLayout.jsx` (renders public shell vs `AuthenticatedLayout`)
- `pages/` — `HomePage`, `NotFoundPage`, `auth/*`, `profile/UserProfilePage`, `admin/*` (`AdminDashboard`, `AdminUsersPage`, `AdminOrganizationsPage`, `AdminPartnerReview`, `AdminCoordinatorsPage`, `AdminReportsPage`, `AdminAuditPage`), `coordinator/*`, `partner/*`, `volunteer/*` (including `VolunteerHistoryPage`), `notifications/NotificationsPage`
- `routes/` — `AppRoutes.jsx`, `ProtectedRoute.jsx`, `RoleBasedRoute.jsx`

---

## 7. Core Workflows & Business Rules

1. **Account Governance & Partner Verification:** Admin registers/activates/deactivates users and assigns `assignedAreas` to Field Coordinators. Partner organization registration creates `PENDING`; Admin `approve` transitions to `VERIFIED`, `reject` requires `reason` (`REJECTED`), and partner `resubmit` resets `REJECTED -> PENDING`. Verified organizations lock `name`, `type`, and `serviceArea`; Coordinators can read `VERIFIED` partners only.
2. **Area-Scoped Community Needs & Matching:** Supports categories `FOOD`, `WATER`, `CLOTHING`, `SHELTER`, `HYGIENE`, `MEDICAL_SUPPLIES`, `OTHER` and units `KG`, `LITRE` (fractional permitted) vs `PACKET`, `PIECE`, `KIT`, `BOX`, `UNIT` (whole integers). Field Coordinators can create, verify, match, allocate, dispatch, and confirm deliveries only within their `assignedAreas`. Scheduled jobs (`NeedExpiryServiceImpl`, `ResourceOfferExpiryServiceImpl`) automatically expire overdue records under `SYSTEM` attribution.
3. **Quantity Accounting (Modules 6 & 8):**
   - `activeReservedQuantity` = sum of `Allocation.allocatedQty` in `RESERVED`, `PROPOSED`, `CONFIRMED`, `DISPATCHED`, or unverified `DELIVERED`
   - `verifiedDeliveredQuantity` = sum of `Allocation.allocatedQty` in `FULFILLED` (or `DELIVERED` with verified `DeliveryProof`)
   - `remainingUnfulfilledQuantity = max(0, totalQuantity - verifiedDeliveredQuantity)`
   - `remainingAllocatableQuantity = max(0, totalQuantity - activeReservedQuantity - verifiedDeliveredQuantity)`
4. **Dispatch & Delivery Verification:** Pre-pickup modifications (`reassign`, `reschedule`, `cancel`) preserve or release reservations atomically without corrupting quantities. Physical delivery (`DELIVERED`) creates a `PENDING` `DeliveryProof`; only a valid single-use 6-digit recipient acknowledgement code or authorized coordinator confirmation transitions `DispatchTask -> CONFIRMED` and `Allocation -> FULFILLED`.
5. **Notifications & Audit History:** Event-based notifications share caller transactions; `NotificationScheduler` handles 6 time-based triggers (`NEED_EXPIRING`, `OFFER_EXPIRING`, `PICKUP_REMINDER`, `DELIVERY_REMINDER`, `TASK_OVERDUE`, `VERIFICATION_OVERDUE`) using `REQUIRES_NEW` + unique constraint `(recipient_id, event_key)`. `AuditEvent` stores `USER` and `SYSTEM` records immutably (no edit/delete APIs; unsupported write verbs return `405`).

---

## 8. Security, Privacy & SDG Alignment

- **Security:** Stateless HMAC-SHA256 JWT authentication, BCrypt password and ack-code hashing, role guards on backend (`SecurityConfig` + `@PreAuthorize`), ownership isolation on partner/volunteer/notification endpoints, `Cache-Control: no-store` + `X-Content-Type-Options: nosniff` on sensitive responses/exports, MIME/size/UUID-filename/path-traversal checks for uploaded evidence (`EVIDENCE_STORAGE_DIR`), and OWASP CSV formula-injection neutralization (`CsvSupport`).
- **Privacy:** Exact residential addresses, national ID numbers, personal medical files, `passwordHash`, `acknowledgementCodeHash`, and plaintext codes are never collected or returned in normal APIs/exports/notifications/audits.
- **SDG Alignment:** Reports map operational coordination metrics across SDGs 1, 2 (`FOOD`), 3 (`HYGIENE`/`MEDICAL_SUPPLIES`), 6 (`WATER`), 12 (offer utilization), and 17 (partner/volunteer participation) with an explicit disclaimer that these are platform coordination metrics, not official UN SDG measurements.

---

## 9. Environment & MySQL Setup

Create both schemas in MySQL 8.0:

```sql
CREATE DATABASE IF NOT EXISTS relieflink;
CREATE DATABASE IF NOT EXISTS relieflink_test;
```

If upgrading a schema originally created in Module 1, ensure status and proof columns support Module 4–8 values non-destructively:

```sql
ALTER TABLE aid_needs MODIFY COLUMN status VARCHAR(30) NOT NULL;
ALTER TABLE resource_offers MODIFY COLUMN status VARCHAR(30) NOT NULL;
ALTER TABLE allocations MODIFY COLUMN status VARCHAR(30) NOT NULL;
ALTER TABLE dispatch_tasks MODIFY COLUMN status VARCHAR(30) NOT NULL;
ALTER TABLE delivery_proofs MODIFY COLUMN acknowledgement_code_hash VARCHAR(255) NULL;
ALTER TABLE notifications MODIFY COLUMN type VARCHAR(50) NOT NULL;
ALTER TABLE users MODIFY COLUMN is_active BIT(1) NOT NULL DEFAULT b'1';
-- If upgrading an existing database where pre-existing rows defaulted is_active to 0:
-- UPDATE users SET is_active = b'1' WHERE is_active = b'0';
```

Set environment variables using [.env.example](.env.example) (never commit real `.env` files or secrets):
- **Database & Security:** `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `JWT_SECRET`, `JWT_EXPIRATION_MS` (`86400000`), `SPRING_PROFILES_ACTIVE` (`dev`), `SERVER_PORT` (`8080`), `CORS_ALLOWED_ORIGINS` (`http://localhost:5173`)
- **Dev Seeding (`dev` profile only):** `ADMIN_NAME`, `ADMIN_EMAIL`, `ADMIN_PASSWORD`, `COORDINATOR_NAME`, `COORDINATOR_EMAIL`, `COORDINATOR_PASSWORD`, `COORDINATOR_AREAS`
- **Acknowledgement, Evidence & Reports:** `ACK_VALIDITY_HOURS` (`24`), `ACK_MAX_ATTEMPTS` (`5`), `ACK_GENERATION_COOLDOWN_SECONDS` (`30`), `ACK_MAX_GENERATIONS_PER_TASK` (`5`), `EVIDENCE_STORAGE_DIR` (`./uploads/delivery-evidence`), `EVIDENCE_MAX_FILE_BYTES` (`5242880`), `REPORTS_MAX_EXPORT_ROWS` (`5000`)
- **Schedulers & Notifications:** `NEED_EXPIRY_CHECK_INTERVAL_MS` (`60000`), `OFFER_EXPIRY_CHECK_INTERVAL_MS` (`60000`), `NOTIFICATION_SCHEDULER_ENABLED` (`true`), `NOTIFICATION_SCHEDULER_INTERVAL_MS` (`300000`), `NOTIFICATION_SCHEDULER_BATCH_SIZE` (`100`), `NOTIFICATION_EXPIRY_REMINDER_HOURS` (`24`), `NOTIFICATION_PICKUP_REMINDER_HOURS` (`2`), `NOTIFICATION_DELIVERY_REMINDER_HOURS` (`2`), `NOTIFICATION_VERIFICATION_REMINDER_HOURS` (`24`), `NOTIFICATION_OVERDUE_COOLDOWN_HOURS` (`24`)
- **Frontend ([frontend/.env.example](frontend/.env.example)):** `VITE_API_BASE_URL` (`http://localhost:8080`)

---

## 10. Spring Tools for Eclipse, Startup & Testing

### Spring Tools for Eclipse Import
1. **File -> Import -> Maven -> Existing Maven Projects**.
2. Select `ReliefLink_Project` (detects `pom.xml`).
3. Ensure JDK 27 and Lombok annotation processing are configured; launch `com.relieflink.ReliefLinkApplication` with `DB_USERNAME`, `DB_PASSWORD`, and `JWT_SECRET` in Run Configurations.

### Commands (PowerShell)

```powershell
# Backend: compile, execute all 13 test suites against relieflink_test, and build executable JAR
.\mvnw.cmd clean package

# Backend: run live server (port 8080, dev profile)
.\mvnw.cmd spring-boot:run

# Frontend: install dependencies, run Vitest suite, dev server (port 5173), and production build
cd frontend
npm ci
npm test
npm run dev
npm run build
```

---

## 11. Verified Test Results & Known Limitations

- **Backend (`.\mvnw.cmd clean package` against MySQL `relieflink_test`):** **58 passed, 0 failed, 0 errors, 0 skipped** across 14 test classes, including [AdminAndRoleSeparationIntegrationTest.java](src/test/java/com/relieflink/AdminAndRoleSeparationIntegrationTest.java), [FinalIntegrationAndConcurrencyTest.java](src/test/java/com/relieflink/FinalIntegrationAndConcurrencyTest.java), and [NotificationAndAuditIntegrationTest.java](src/test/java/com/relieflink/NotificationAndAuditIntegrationTest.java). JAR `target/relieflink-0.0.1-SNAPSHOT.jar` built cleanly.
- **Frontend (`npm test -- --maxWorkers=2` + `npm run build`):** **12 test files passed, 54 tests passed** (Vitest/JSDOM, using mocked API modules), including [AdminAndUxSimplification.test.jsx](frontend/src/test/AdminAndUxSimplification.test.jsx); `vite build` succeeded cleanly (`dist/` produced in 10.48s). Note: no dedicated ESLint `lint` script is configured in `frontend/package.json`.
- **Live Server & API Check (`relieflink` database, live JAR on `:8080` + Vite on `:5173`):**
  - Verified live Vite HTML (`200 OK`, `552` bytes), CORS preflight (`200 OK`, `Allow-Origin: http://localhost:5173`), `/api/health` (`UP`), Admin seeding & login (`POST /api/auth/login` -> `ADMIN`), `/api/auth/me` (`active=true`), public registration blocking of `ADMIN` and `COORDINATOR` (`403`), `/api/admin/dashboard` (`11` users, `3` orgs, `4` coordinators), `/api/admin/users`, `/api/admin/coordinators`, `/api/admin/partners`, `/api/admin/reports/overview`, and `/api/admin/audit` (`41` events).
- **Known Limitations:**
  - Automated live Chrome browser UI execution could not run because Chrome remote debugging (`DevToolsActivePort`) was unavailable in this environment; interactive Chrome visual/UI testing should be walked manually using the checklist in [docs/ARCHITECTURE_API_AND_DEMO.md](docs/ARCHITECTURE_API_AND_DEMO.md).
  - Notifications use in-app MySQL persistence and 30-second frontend polling (no WebSockets, email, SMS, or push notifications).
  - No standalone external hackathon problem-statement file existed in the workspace, so requirement traceability is mapped against Modules 1–12 and the Admin Role Separation & UI/UX Simplification specifications.
