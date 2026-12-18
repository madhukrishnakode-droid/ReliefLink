# ReliefLink

ReliefLink is a full-stack non-emergency Disaster Resource Coordination platform connecting **partner organizations**, **field coordinators**, and **volunteers** to register and verify community resource needs, publish available partner offers, match and reserve quantities without over-allocation, coordinate dispatch pickups and deliveries, verify fulfilment, inspect role-based dashboards and analytical reports, and maintain persistent notifications and audit history.

> **Non-Emergency Safety Notice:** ReliefLink is intended for non-emergency humanitarian resource coordination and is **not** a replacement for official emergency services. Immediate threats to life or safety must always be directed to official emergency services.

---

## 1. Problem Statement & Proposed Solution

During non-emergency humanitarian recovery, resource coordination frequently breaks down across fragmented spreadsheets: partner contributions lack verification, requests risk double-allocation across teams, unverified physical drop-offs inflate delivery numbers, and coordinators lack category/area visibility.

ReliefLink addresses these gaps through:
- **Verified Onboarding & Eligibility:** Partner organizations (`PENDING -> VERIFIED | REJECTED`) and community needs (`PENDING -> OPEN | REJECTED`) require coordinator verification before entering matching.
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

---

## 3. User Roles (Strictly 3 Roles)

1. **`COORDINATOR` (Field Coordinator):** Verifies partner organizations, registers/verifies/cancels needs, matches compatible offers, creates/cancels allocations, assigns/reassigns/reschedules/cancels dispatches, generates acknowledgement codes, reviews delivery proofs, monitors dashboards/reports, and audits system history. Cannot be self-registered publicly.
2. **`PARTNER` (Partner Organization):** Registers one organization profile, updates/resubmits rejected profiles, publishes/updates/withdraws resource offers once verified, views own allocations, contributions, dashboards, and partner reports.
3. **`VOLUNTEER` (Volunteer):** Accepts/declines assigned dispatch tasks, confirms pickup, records physical delivery and discrepancies, submits recipient acknowledgement codes or delivery evidence, and tracks personal dashboard/task history.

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
    Security --> Controllers["24 REST Controllers (com.relieflink.controllers)"]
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
- `config/` — `AppConfig` (CORS, `@EnableScheduling`, `Clock` bean), `DataInitializer` (dev-only coordinator seeding)
- `controllers/` — `AuthController`, `HealthController`, `RoleAccessController`, `CoordinatorPartnerController`, `PartnerProfileController`, `AidNeedController`, `CoordinatorOfferController`, `PartnerOfferController`, `ResourceMatchingController`, `CoordinatorAllocationController`, `PartnerAllocationController`, `CoordinatorDispatchController`, `CoordinatorVolunteerController`, `VolunteerTaskController`, `CoordinatorDeliveryController`, `VolunteerDeliveryController`, `PartnerContributionController`, `CoordinatorDashboardController`, `PartnerDashboardController`, `VolunteerDashboardController`, `ReportController`, `PartnerReportController`, `NotificationController`, `CoordinatorAuditController`
- `dto/`, `exceptions/` (`GlobalExceptionHandler`), `models/`, `repos/`, `security/` (`SecurityConfig`, `JwtService`, `JwtAuthenticationFilter`, `CustomUserDetailsService`), `services/`

### Frontend (`frontend/src/`)
- `api/` — `axiosInstance.js`, `axiosClient.js`, and role/module API clients (`auth`, `partner`, `need`, `offer`, `matching`, `allocation`, `dispatch`, `volunteer`, `delivery`, `dashboard`, `report`, `notification`, `audit`, `health`)
- `components/` — `Navbar`, `ConfirmModal`, status/badge helpers, `reports/`, `notifications/NotificationBell.jsx`
- `context/` — `AuthContext.jsx`, `NotificationContext.jsx`
- `layouts/` — `MainLayout.jsx`
- `pages/` — `HomePage`, `NotFoundPage`, `auth/*`, `coordinator/*`, `partner/*`, `volunteer/*`, `notifications/NotificationsPage`
- `routes/` — `AppRoutes.jsx`, `ProtectedRoute.jsx`, `RoleBasedRoute.jsx`

---

## 7. Core Workflows & Business Rules

1. **Partner Verification:** Registration creates `PENDING`; coordinator `approve` transitions to `VERIFIED`, `reject` requires `reason` (`REJECTED`), and partner `resubmit` resets `REJECTED -> PENDING`. Verified organizations lock `name`, `type`, and `serviceArea`.
2. **Community Needs & Resource Offers:** Supports categories `FOOD`, `WATER`, `CLOTHING`, `SHELTER`, `HYGIENE`, `MEDICAL_SUPPLIES`, `OTHER` and units `KG`, `LITRE` (fractional permitted) vs `PACKET`, `PIECE`, `KIT`, `BOX`, `UNIT` (whole integers). Scheduled jobs (`NeedExpiryServiceImpl`, `ResourceOfferExpiryServiceImpl`) automatically expire overdue records under `SYSTEM` attribution.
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
```

Set environment variables using [.env.example](.env.example) (never commit real `.env` files or secrets):
- **Database & Security:** `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `JWT_SECRET`, `JWT_EXPIRATION_MS` (`86400000`), `SPRING_PROFILES_ACTIVE` (`dev`), `SERVER_PORT` (`8080`), `CORS_ALLOWED_ORIGINS` (`http://localhost:5173`)
- **Dev Seeding (`dev` profile only):** `COORDINATOR_NAME`, `COORDINATOR_EMAIL`, `COORDINATOR_PASSWORD`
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

- **Backend (`.\mvnw.cmd clean package` against MySQL `relieflink_test`):** **55 passed, 0 failed, 0 errors, 0 skipped** across all 13 test classes, including [FinalIntegrationAndConcurrencyTest.java](src/test/java/com/relieflink/FinalIntegrationAndConcurrencyTest.java) (full 12-step demonstration E2E workflow + Concurrency Scenarios C & E) and [NotificationAndAuditIntegrationTest.java](src/test/java/com/relieflink/NotificationAndAuditIntegrationTest.java). JAR `target/relieflink-0.0.1-SNAPSHOT.jar` built cleanly.
- **Frontend (`npm test -- --maxWorkers=2` + `npm run build`):** **11 test files passed, 50 tests passed** (Vitest/JSDOM, using mocked API modules); `vite build` succeeded cleanly (`dist/` produced in 11.63s). Note: no dedicated ESLint `lint` script is configured in `frontend/package.json`.
- **Live Server & MySQL Integrity Check (`relieflink` database, live JAR on `:8080` + Vite on `:5173`):**
  - Executed 15 SQL integrity queries on `relieflink`: **0 violations** (no duplicate emails, invalid roles, orphaned allocations/proofs/notifications, invalid timestamps, or inconsistent `CONFIRMED` proofs).
  - Live HTTP probe responses: Vite HTML `200 OK` (`552` bytes), `/api/health` (`UP`, `1057 ms` cold), `/api/coordinator/dashboard` (`518 ms`), `/api/reports/overview` (`199 ms`), `/api/reports/impact` (`276 ms`), `/api/notifications/summary` (`171 ms`), `/api/notifications?page=0&size=20` (`284 ms`), `/api/coordinator/audit?page=0&size=20` (`485 ms`), `/api/coordinator/audit/export` (`200 OK`, `750 ms`, `7668` bytes CSV).
- **Known Limitations:**
  - Automated live Chrome browser UI execution could not run because Chrome remote debugging (`DevToolsActivePort`) was unavailable in this environment; interactive Chrome visual/UI testing should be walked manually using the checklist in [docs/ARCHITECTURE_API_AND_DEMO.md](docs/ARCHITECTURE_API_AND_DEMO.md).
  - Notifications use in-app MySQL persistence and 30-second frontend polling (no WebSockets, email, SMS, or push notifications).
  - No standalone external hackathon problem-statement file existed in the workspace, so requirement traceability is mapped against Modules 1–12 specifications.
