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
- **Module 9 – Role-Based Dashboards:** Completed
- **Module 10 – Reports and Analytics:** Completed
  - Read-only analytical services (`ReportServiceImpl`, `ReportExportServiceImpl`, `ReportValidationSupport`) reusing Module 6 centralized accounting, Module 8 verified fulfilment logic, and Module 9 KPI definitions
  - System-wide coordinator endpoints (`GET /api/reports/overview`, `/needs`, `/categories`, `/areas`, `/resources`, `/allocations`, `/deliveries`, `/fulfilment`, `/partners`, `/volunteers`, `/trends`, `/impact`, and `/{reportType}/export`) plus organization-scoped partner endpoints (`GET /api/partner/reports/contributions`, `/resources`, and `/export` routes)
  - Server-side multi-criteria filter validation, allowlisted sorting, default 20-row pagination (max 100), date-only inclusive end-day `[from 00:00, to+1d 00:00)` semantics, `COHORT` vs `VERIFICATION_ACTIVITY` fulfilment modes, unit-safe grouping, delivery/verification delay calculations, chronological zero-filled trends (`DAILY`/`WEEKLY`/`MONTHLY`), and SDG-aligned operational indicators
  - Hardened RFC-4180 UTF-8 CSV export (`Content-Disposition`, `nosniff`, `no-store`) with OWASP formula-injection neutralization, configurable `max-export-rows` (`5000`) fail-fast (`413`) protection, and `REPORT_EXPORTED` audit logging on successful exports only
  - Responsive React Reports workspace (`CoordinatorReportsPage`, `PartnerReportsPage`, shared `ReportFilters`, `ReportHeader`, `ReportSummaryCards`, `ReportChart`, `ReportTable`, `ExportCSVButton`) with role route protection and Navbar links

Upcoming modules (not yet implemented): Notifications and Audit History (Module 11) and Final Integration and Testing (Module 12).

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

### Role-Based Dashboards (Module 9)
- **Endpoints:**
  - `GET /api/coordinator/dashboard` (`ROLE_COORDINATOR`): Needs, verified-org active available offers, active allocations, distinct volunteers, dispatch & distinct delivery verification metrics, need lifecycle distribution, category/area verified fulfilment percentages, urgent needs, overdue dispatches, pending verifications, attention items, and top 8 recent audit events.
  - `GET /api/partner/dashboard` (`ROLE_PARTNER`): Organization verification status (including onboarding prompt if missing), offer lifecycle distribution, centralized per-offer quantity breakdown (`remainingUncommittedQuantity` vs `currentlyAllocatableQuantity`), recent allocations, recent verified contributions, and attention items.
  - `GET /api/volunteer/dashboard` (`ROLE_VOLUNTEER`): Personal task counts, overdue indicator, task lifecycle distribution, 4-week rolling verified delivery activity chart, actionable & upcoming task previews, recent verified completed deliveries, and attention items.
- **Metric & Verified Fulfilment Formulas:**
  - **Open Needs:** Verified needs in `OPEN`, `PARTIALLY_FULFILLED`, `PARTIALLY_ALLOCATED`, or `ALLOCATED` whose `validUntil` has not passed and `verifiedDeliveredQuantity < quantity`.
  - **Eligible Need Fulfilment Denominator:** Verified needs excluding `PENDING`, `REJECTED`, and `CANCELLED` (expired verified needs remain included so unmet historical demand is not hidden).
  - **Average Verified Need Fulfilment (%):** `avg(min(verifiedDeliveredQty, requiredQty) / requiredQty) * 100` across eligible needs (`null` when 0 eligible needs). Incompatible units (`KG`, `LITRE`, `PIECE`, etc.) are never summed across categories or areas.
  - **Fully Fulfilled Need Rate (%):** `(count(FULFILLED eligible needs) / count(eligible needs)) * 100`.
  - **Uncommitted vs Currently Allocatable Offer Quantity:** Uncommitted = `max(0, offered - reserved - verifiedDelivered)`. Currently allocatable equals uncommitted only when the partner organization is `VERIFIED`, offer status is active, and `now` is within `[availableFrom, availableUntil)`; otherwise `0`.
  - **Overdue Tasks:** Active tasks (`ASSIGNED`, `ACCEPTED`, `PICKED_UP`) past `COALESCE(plannedDeliveryAt, plannedAt)`. `DELIVERED` awaiting verification is never marked overdue.
- **Data Refresh & Authorization:** Dashboards use strict `@PreAuthorize` + principal-derived ownership (cross-role access returns `403`), abort stale in-flight requests, refresh every 60s when visible and on focus/manual refresh, and preserve previously loaded state on recoverable refresh errors.
- **Known Scope Limitations & Dependencies for Module 10:** Replaced by Module 10 implementation below.

### Reports and Analytics (Module 10)
- **Available Report Types & APIs:**
  - Coordinator (`ROLE_COORDINATOR`): `/api/reports/overview`, `/needs`, `/categories`, `/areas`, `/resources`, `/allocations`, `/deliveries`, `/fulfilment`, `/partners`, `/volunteers`, `/trends`, `/impact`, and `/api/reports/{reportType}/export`
  - Partner (`ROLE_PARTNER`): `/api/partner/reports/contributions`, `/api/partner/reports/resources`, `/api/partner/reports/contributions/export`, `/api/partner/reports/resources/export` (principal-derived organization isolation; returns empty onboarding state when no org exists)
- **Date Filtering Semantics:** Supports `YYYY-MM-DD` (inclusive `[from 00:00:00, to+1d 00:00:00)`) and ISO date-time bounds: Needs/Categories/Areas/Offers/Allocations filter by `createdAt`; Deliveries by `COALESCE(deliveredAt, plannedDeliveryAt, plannedAt)`; Verified Fulfilment `COHORT` by `AidNeed.createdAt` vs `VERIFICATION_ACTIVITY` by `DeliveryProof.confirmedAt`; Partner Contributions by `confirmedAt`.
- **Formulas:**
  - **Resource Utilization:** Reservation `% = reserved / offered * 100`, Verified `% = verified / offered * 100`, Committed `% = (reserved + verified) / offered * 100`; uncommitted vs currently allocatable separated identically to Module 9.
  - **Allocation Fulfilment Rate:** `fulfilled / (total - cancelled) * 100`.
  - **Delivery Performance:** On-time rate evaluates non-cancelled delivered tasks with a valid deadline (`!deliveredAt.isAfter(plannedDeliveryAt)`), excluding pending verification and cancelled tasks; physical delivery delay (`max(0, deliveredAt - plannedDeliveryAt)`) and verification delay (`confirmedAt - deliveredAt`) reported in hours (latest planned deadline used; schedule diffs preserved in audit logs).
  - **SDG-Aligned Operational Indicators:** Mapped across SDG 1, 2 (`FOOD`), 3 (`HYGIENE`/`MEDICAL_SUPPLIES`), 6 (`WATER`), 12 (offer utilization), and 17 (partner/volunteer participation) with explicit disclaimer (`not official UN SDG measurements`); `householdSizeBand` reports record counts without claiming unique households/lives saved.
- **CSV Export & Security:** RFC-4180 UTF-8 CSV streaming up to `REPORTS_MAX_EXPORT_ROWS` (`5000`; throws `413` instead of silent truncation), prefix-neutralizes untrusted strings starting with `=`, `+`, `-`, `@`, `\t`, or `\r` while keeping numbers unquoted, omits secrets/hashes/private contacts, and records `REPORT_EXPORTED` `AuditEvent` after successful generation.

### Notifications & Audit History (Module 11)
- **In-App Notification Center (`/api/notifications/**`, `/notifications` UI route):**
  - Persistent `notifications` table indexed on `(recipient_id, is_read, created_at)`, `(recipient_id, created_at)`, and `(created_at)` with `uk_notif_recipient_event_key(recipient_id, event_key)` enforcing duplicate prevention even under concurrent scheduler runs (`Propagation.REQUIRES_NEW`).
  - Role-targeted **event-based notifications** within operational `@Transactional` boundaries across Partner (`PARTNER_REGISTERED`, `PARTNER_VERIFIED`, `PARTNER_REJECTED`, `PARTNER_RESUBMITTED`), Community Needs (`NEED_CREATED`, `NEED_VERIFIED`, `NEED_REJECTED`, `NEED_EXPIRED`, `NEED_PARTIALLY_FULFILLED`, `NEED_FULFILLED`), Resource Offers (`OFFER_PUBLISHED`, `OFFER_EXPIRED`, `OFFER_EXHAUSTED`, `OFFER_WITHDRAWN`), Allocations (`ALLOCATION_CREATED`, `ALLOCATION_CANCELLED`), Dispatch (`TASK_ASSIGNED`, `TASK_REASSIGNED`, `TASK_ACCEPTED`, `TASK_DECLINED`, `TASK_CANCELLED`), and Delivery/Verification (`RESOURCE_PICKED_UP`, `DELIVERY_REPORTED`, `DELIVERY_AWAITING_VERIFICATION`, `DELIVERY_EVIDENCE_REJECTED`, `DELIVERY_DISCREPANCY_REPORTED`, `DELIVERY_VERIFIED`).
  - Scheduled **time-based reminders** (`NotificationScheduler` using injectable `Clock`) generating `NEED_EXPIRING`, `OFFER_EXPIRING`, `PICKUP_REMINDER`, `DELIVERY_REMINDER`, `TASK_OVERDUE` (`CRITICAL` + cooldown window, stopping alerts to previously reassigned volunteers), and `VERIFICATION_OVERDUE`.
  - Principal-owned endpoints: `GET /api/notifications` (filterable by `read=ALL|UNREAD|READ`, `type`, `severity`, `fromDate`, `toDate` + pagination), `GET /api/notifications/summary`, `GET /api/notifications/unread-count`, `GET /api/notifications/{id}`, `PATCH /api/notifications/{id}/read`, `PATCH /api/notifications/read-all`.
  - Frontend `NotificationContext` (30s visibility-aware polling, reset on logout/account switch), accessible `NotificationBell` dropdown (unread badge capped at `99+`, top 5 notifications, Mark All as Read, authorized role-safe deep linking), and `NotificationsPage`.
- **Centralized Audit History (`ROLE_COORDINATOR`, `/api/coordinator/audit/**`, `/coordinator/audit` UI route):**
  - Extended `audit_events` non-destructively with `actor_name_at_event`, `actor_role_at_event`, `source` (`USER` vs `SYSTEM`), and indexes on `action` / `source` alongside `USER_REGISTERED` registration logging and automated `SYSTEM` expiry tracking.
  - Strictly immutable read-only endpoints (`GET /api/coordinator/audit` filtering by `actorId`, `actorRole`, `action`, `entityType`, `entityId`, `source`, `fromDate`, `toDate`, `search` with allowlisted sorting & server pagination; `GET /api/coordinator/audit/{id}`; `GET /api/coordinator/audit/export` reusing shared `CsvSupport` formula-injection protection & `REPORTS_MAX_EXPORT_ROWS` limit, recording `AUDIT_EXPORTED` without recursion).
  - Non-coordinators receive HTTP `403` and unsupported write verbs (`PUT`/`PATCH`/`DELETE`) return `405 Method Not Allowed`.
- **Known Limitations:** Delivery remains strictly in-app database persistence (no WebSockets, email, SMS, or push notifications); final integration & verification belongs to Module 12.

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
- `NOTIFICATION_SCHEDULER_ENABLED` (`true`), `NOTIFICATION_SCHEDULER_INTERVAL_MS` (`300000`), `NOTIFICATION_SCHEDULER_BATCH_SIZE` (`100`), `NOTIFICATION_EXPIRY_REMINDER_HOURS` (`24`), `NOTIFICATION_PICKUP_REMINDER_HOURS` (`2`), `NOTIFICATION_DELIVERY_REMINDER_HOURS` (`2`), `NOTIFICATION_VERIFICATION_REMINDER_HOURS` (`24`), `NOTIFICATION_OVERDUE_COOLDOWN_HOURS` (`24`)
- `APP_UPLOAD_DIR` (default `uploads/delivery-proofs`), `ACK_CODE_EXPIRATION_HOURS` (`24`), `ACK_CODE_MAX_ATTEMPTS` (`5`), `ACK_CODE_REGEN_COOLDOWN_SECONDS` (`30`), `ACK_CODE_MAX_GENERATIONS` (`5`), `REPORTS_MAX_EXPORT_ROWS` (`5000`)
- `COORDINATOR_NAME`, `COORDINATOR_EMAIL`, `COORDINATOR_PASSWORD` (`dev` profile only)
- Frontend ([frontend/.env.example](frontend/.env.example)): `VITE_API_BASE_URL`

## Setup, Startup & Testing Instructions

```powershell
# Run all 53 backend integration tests (across 12 test classes) against isolated relieflink_test DB
.\mvnw.cmd clean test

# Start Spring Boot backend
.\mvnw.cmd spring-boot:run

# Run all 48 frontend tests (across 10 Vitest suites) and production build (inside frontend/)
npm install
npm test
npm run dev
npm run build
```

## Latest Verified Results (Module 11)
- **Backend (`.\mvnw.cmd clean test`):** `53 passed, 0 failed, 0 errors, 0 skipped` across 12 test classes (including `NotificationAndAuditIntegrationTest` covering event notifications, recipient isolation, all 6 scheduler reminder types, reassigned-volunteer exclusion, concurrent duplicate prevention, rollback safety, audit filtering/immutability, and CSV formula/row-limit security).
- **Frontend (`npm test` + `npm run build`):** `10 test files passed, 48 tests passed` (Vitest/JSDOM); `vite build` succeeded cleanly.
- **Live Server & MySQL Check (`relieflink` MySQL):** Verified `notifications` table + 3 indexes + `uk_notif_recipient_event_key`, `audit_events` extended non-destructively (35 preserved audit rows), `/api/health` UP, `/api/notifications/summary` (`204 ms`), `/api/notifications` (`106 ms`), `/api/coordinator/audit` (`162 ms`), and `/api/coordinator/audit/export` (`196 ms`, `7,502` bytes `text/csv`).
