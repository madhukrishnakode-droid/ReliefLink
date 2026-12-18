# ReliefLink Architecture, API Reference, Traceability & Demonstration Guide

> **Non-Emergency Scope Notice:** ReliefLink is a non-emergency humanitarian resource coordination platform and is **not** a replacement for official emergency services. Immediate threats to life or safety must always be directed to official emergency responders.

---

## 1. System Architecture

ReliefLink follows a layered full-stack monolithic architecture backed by relational ACID persistence in MySQL:

```mermaid
flowchart LR
    UI["React 19 + Vite 6 Frontend (Port 5173)\nAxios + Bootstrap 5 + Recharts 2"] -->|"HTTP/JSON + Bearer JWT"| SEC["Spring Security Filter Chain\nStateless JWT + CORS + @PreAuthorize"]
    SEC --> CTRL["REST Controllers (com.relieflink.controllers)"]
    CTRL --> SVC["Business Services (com.relieflink.services)\nREAD_COMMITTED + Pessimistic Row Locks"]
    SVC --> QA["QuantityAccountingService & FulfilmentService"]
    SVC --> AUD["AuditService (USER / SYSTEM)"]
    SVC --> NOTIF["NotificationService (In-Transaction & REQUIRES_NEW)"]
    SCHED["NotificationScheduler & Expiry Services (@Scheduled)"] --> SVC
    SVC --> REPO["Spring Data JPA Repositories (com.relieflink.repos)"]
    REPO --> DB[("MySQL 8.0\nrelieflink / relieflink_test")]
    CTRL --> ERR["GlobalExceptionHandler (@RestControllerAdvice)"]
```

---

## 2. Database Entity-Relationship Model

All entities live in `com.relieflink.models` and map to MySQL tables with foreign keys, optimistic `@Version` columns where concurrent updates occur (`resource_offers`, `allocations`, `dispatch_tasks`), and database indexes:

```mermaid
erDiagram
    USERS ||--o| PARTNER_ORGANIZATIONS : "owns (1:1 PARTNER)"
    USERS ||--o{ PARTNER_ORGANIZATIONS : "verifies (verified_by)"
    USERS ||--o{ AID_NEEDS : "creates (created_by)"
    USERS ||--o{ AID_NEEDS : "verifies (verified_by)"
    USERS ||--o{ ALLOCATIONS : "creates / cancels"
    USERS ||--o{ DISPATCH_TASKS : "assigned as volunteer / assigns / cancels"
    USERS ||--o{ DELIVERY_PROOFS : "submits / reviews / confirms"
    USERS ||--o{ NOTIFICATIONS : "receives (recipient_id)"
    USERS |o--o{ AUDIT_EVENTS : "actor (nullable for SYSTEM)"

    PARTNER_ORGANIZATIONS ||--o{ RESOURCE_OFFERS : "publishes (partner_id)"
    AID_NEEDS ||--o{ ALLOCATIONS : "receives (need_id)"
    RESOURCE_OFFERS ||--o{ ALLOCATIONS : "supplies (offer_id)"
    ALLOCATIONS ||--o| DISPATCH_TASKS : "dispatched via (allocation_id)"
    DISPATCH_TASKS ||--o| DELIVERY_PROOFS : "verified by (dispatch_id)"
```

---

## 3. REST API Reference

All protected routes require header `Authorization: Bearer <jwt>`. Cross-role calls return HTTP `403 Forbidden`; unauthenticated calls return `401 Unauthorized`; validation failures return `400 Bad Request`; lifecycle conflicts return `409 Conflict`.

### 3.1 Authentication & Health (`AuthController`, `HealthController`)
- `GET /api/health` (`Public`) — Returns `{ status: "UP", application: "ReliefLink", timestamp }`.
- `POST /api/auth/register` (`Public`) — Fields: `name`, `email`, `password` (8–72 chars), `role` (`PARTNER` or `VOLUNTEER` only; `ADMIN` and `COORDINATOR` rejected with `403`). Returns `201`.
- `POST /api/auth/login` (`Public`) — Fields: `email`, `password`. Returns `200` with `{ token, tokenType, expiresIn, userId, name, email, role }`. Inactive accounts are blocked from logging in and active JWTs for deactivated users fail authentication immediately.
- `GET /api/auth/me` (`Authenticated`) — Returns `{ id, name, email, role, active, assignedAreas }` without `passwordHash`.

### 3.2 Administration & Partner Verification (`AdminController`, `AdminPartnerController`, `PartnerProfileController`, `CoordinatorPartnerController`)
- `GET /api/admin/users`, `GET /api/admin/users/{id}`, `PATCH /api/admin/users/{id}/activate`, `PATCH /api/admin/users/{id}/deactivate` (`ADMIN`) — Manage accounts safely (blocks self-deactivation, deactivating the last active `ADMIN`, or unsafe deactivation with active operational work).
- `POST /api/admin/coordinators`, `GET /api/admin/coordinators`, `PUT /api/admin/coordinators/{id}/areas` (`ADMIN`) — Create Field Coordinators and assign authorized `assignedAreas`.
- `GET /api/admin/partners`, `GET /api/admin/partners/{id}`, `PATCH /api/admin/partners/{id}/approve`, `PATCH /api/admin/partners/{id}/reject` (`ADMIN`) — Search/filter organizations, review history, and transition `PENDING -> VERIFIED | REJECTED`.
- `POST /api/partners` (`PARTNER`) — Register one organization per partner (`name`, `type`, `contactPerson`, `contactNumber`, `serviceArea`), initializes `PENDING`.
- `GET /api/partners/me` (`PARTNER`) — View own organization profile (`404` if not yet registered).
- `PUT /api/partners/me` (`PARTNER`) — Update details; `name`/`type`/`serviceArea` locked once `VERIFIED`.
- `POST /api/partners/me/resubmit` (`PARTNER`) — Resubmit `REJECTED` profile back to `PENDING`.
- `GET /api/coordinator/partners`, `GET /api/coordinator/partners/{id}` (`COORDINATOR`) — Read-only directory and profile access strictly limited to `VERIFIED` partner organizations.

### 3.3 Community Needs (`AidNeedController`, `ROLE_COORDINATOR`)
- `POST /api/coordinator/needs` — Create need (`category`, `quantity > 0`, `unit`, `urgency`, `area`, `householdSizeBand`, `description`, `validUntil`), status `PENDING`.
- `GET /api/coordinator/needs`, `GET /api/coordinator/needs/{id}` — Filter (`status`, `category`, `urgency`, `area`, `search`), sort, paginate, inspect accounting & history.
- `PUT /api/coordinator/needs/{id}` — Edit need (locks immutable fields once active commitments exist).
- `PATCH /api/coordinator/needs/{id}/verify` — `PENDING -> OPEN` (rejects expired `validUntil`).
- `PATCH /api/coordinator/needs/{id}/reject` — `PENDING -> REJECTED` with `reason`.
- `PATCH /api/coordinator/needs/{id}/cancel` — Cancel `PENDING` or `OPEN` need without active allocations (`reason` required).

### 3.4 Resource Offers (`PartnerOfferController`, `CoordinatorOfferController`)
- `POST /api/partner/offers` (`PARTNER`, must be `VERIFIED`) — Publish offer (`resourceName`, `category`, `quantity > 0`, `unit`, `area`, `description`, `availableFrom`, `availableUntil`).
- `GET /api/partner/offers`, `GET /api/partner/offers/{id}` (`PARTNER`) — Owned offer history & quantities.
- `PUT /api/partner/offers/{id}` (`PARTNER`, `VERIFIED`) — Update offer; prevents reducing `quantity` below active reserved + verified delivered total.
- `PATCH /api/partner/offers/{id}/withdraw` (`PARTNER`) — Withdraw offer when no active commitments exist (`reason` required).
- `GET /api/coordinator/offers`, `GET /api/coordinator/offers/{id}` (`COORDINATOR`) — Discover eligible active offers (`includeInactive=true` shows historical offers).

### 3.5 Resource Matching & Allocations (`ResourceMatchingController`, `CoordinatorAllocationController`, `PartnerAllocationController`)
- `GET /api/coordinator/matching/needs` (`COORDINATOR`) — Prioritized `OPEN` / `PARTIALLY_FULFILLED` non-expired needs with remaining > 0.
- `GET /api/coordinator/matching/needs/{needId}/offers` (`COORDINATOR`) — Compatible `VERIFIED`-partner offers matching exact `category` + `unit` within `[availableFrom, availableUntil)` ranked deterministically (same-area -> full-coverage -> earliest expiry).
- `POST /api/coordinator/allocations` (`COORDINATOR`) — Reserve quantity (`needId`, `offerId`, `allocatedQty`, `requestId` for idempotency) under `READ_COMMITTED` + pessimistic locks (`AidNeed -> ResourceOffer`), transitions allocation `RESERVED` (`201`).
- `GET /api/coordinator/allocations`, `GET /api/coordinator/allocations/{id}` (`COORDINATOR`) — Filter/inspect allocations.
- `PATCH /api/coordinator/allocations/{id}/cancel` (`COORDINATOR`) — Cancel `RESERVED` allocation without active dispatch (`reason` required), releasing reservation.
- `GET /api/partner/allocations`, `GET /api/partner/allocations/{id}` (`PARTNER`) — Organization-owned allocations only.

### 3.6 Dispatch & Volunteer Execution (`CoordinatorDispatchController`, `CoordinatorVolunteerController`, `VolunteerTaskController`)
- `GET /api/coordinator/dispatch/eligible-allocations` (`COORDINATOR`) — `RESERVED` allocations ready for dispatch.
- `GET /api/coordinator/volunteers`, `GET /api/coordinator/volunteers/{id}` (`COORDINATOR`) — Volunteer directory + live workload counts.
- `POST /api/coordinator/dispatch` (`COORDINATOR`) — Assign volunteer with pickup/delivery schedule validation + overlap check (`ASSIGNED`, `Allocation -> DISPATCHED`).
- `GET /api/coordinator/dispatch`, `GET /api/coordinator/dispatch/{id}` (`COORDINATOR`) — Inspect/filter tasks + overdue indicators.
- `PATCH /api/coordinator/dispatch/{id}/reassign`, `/reschedule`, `/cancel`, `/replan` (`COORDINATOR`) — Pre-pickup modifications/cancellations and cancelled-task replanning.
- `GET /api/volunteer/tasks`, `GET /api/volunteer/tasks/{id}` (`VOLUNTEER`) — Own tasks only.
- `PATCH /api/volunteer/tasks/{id}/accept`, `PATCH /api/volunteer/tasks/{id}/decline` (`VOLUNTEER`) — Accept or decline with `reason`.

### 3.7 Delivery, Acknowledgement & Verified Fulfilment (`VolunteerDeliveryController`, `CoordinatorDeliveryController`, `PartnerContributionController`)
- `PATCH /api/volunteer/tasks/{id}/pickup` (`VOLUNTEER`) — `ACCEPTED -> PICKED_UP`.
- `PATCH /api/volunteer/tasks/{id}/deliver` (`VOLUNTEER`) — `PICKED_UP -> DELIVERED` (`reportedDeliveredQty == allocatedQty`, creates `PENDING` proof; does **not** credit fulfilment yet).
- `POST /api/volunteer/tasks/{id}/discrepancy` (`VOLUNTEER`) — Flag shortage/damage -> `UNDER_REVIEW` (blocks self-service ack code).
- `POST /api/volunteer/tasks/{id}/acknowledge` (`VOLUNTEER`) — Submit 6-digit ack code (BCrypt verified, max attempts = 5, single-use -> `VERIFIED`, `CONFIRMED`, `FULFILLED`).
- `POST /api/volunteer/tasks/{id}/proof` (`VOLUNTEER`) — Submit remarks/URL or JPEG/PNG/PDF upload (`<= 5 MB`) -> `UNDER_REVIEW`.
- `POST /api/volunteer/tasks/{id}/request-review` (`VOLUNTEER`) — Request coordinator manual review (`UNDER_REVIEW`).
- `GET /api/volunteer/tasks/{id}/proof` (`VOLUNTEER`) — Inspect proof status without exposing hashes/codes.
- `POST /api/coordinator/dispatch/{id}/acknowledgement-code` (`COORDINATOR`) — Generate 6-digit code (`Cache-Control: no-store`, rate-limited cooldown & max generations).
- `GET /api/coordinator/deliveries/pending`, `/deliveries`, `/{dispatchId}`, `/{dispatchId}/evidence` (`COORDINATOR`) — Review queues + secure file stream (`X-Content-Type-Options: nosniff`).
- `PATCH /api/coordinator/deliveries/{dispatchId}/confirm`, `/reject` (`COORDINATOR`) — Manual verification (`CONFIRMED`, `FULFILLED`) or evidence rejection (`REJECTED`, dispatch remains `DELIVERED`).
- `GET /api/partner/contributions` (`PARTNER`) — Organization-owned verified contributions only.

### 3.8 Dashboards (`AdminController`, `CoordinatorDashboardController`, `PartnerDashboardController`, `VolunteerDashboardController`)
- `GET /api/admin/dashboard` (`ADMIN`)
- `GET /api/coordinator/dashboard` (`COORDINATOR`, scoped to `assignedAreas`)
- `GET /api/partner/dashboard` (`PARTNER`)
- `GET /api/volunteer/dashboard` (`VOLUNTEER`)

### 3.9 Reports & CSV Exports (`AdminReportController`, `ReportController`, `PartnerReportController`)
- `GET /api/admin/reports/{reportType}`, `GET /api/admin/reports/{reportType}/export` (`ADMIN`, system-wide scope)
- `GET /api/reports/{overview|needs|categories|areas|resources|allocations|deliveries|fulfilment|partners|volunteers|trends|impact}`, `GET /api/reports/{reportType}/export` (`COORDINATOR`, strictly scoped to `assignedAreas`; out-of-area filter rejected with `403`, max rows `5000`, formula neutralization, `REPORT_EXPORTED` audit)
- `GET /api/partner/reports/{contributions|resources}`, `GET /api/partner/reports/{contributions|resources}/export` (`PARTNER`)

### 3.10 Notifications & Audit History (`NotificationController`, `AdminAuditController`)
- `GET /api/notifications` (`Authenticated`, params: `read`, `type`, `severity`, `fromDate`, `toDate`, `page`, `size`)
- `GET /api/notifications/summary` (`Authenticated`) — `{ unreadCount, totalCount, latestNotifications }`
- `GET /api/notifications/unread-count`, `GET /api/notifications/{id}`, `PATCH /api/notifications/{id}/read`, `PATCH /api/notifications/read-all` (`Authenticated`, principal-owned only; Coordinator operational alerts routed strictly by `assignedAreas`)
- `GET /api/admin/audit`, `GET /api/admin/audit/{id}`, `GET /api/admin/audit/export` (`ADMIN` only, params: `actorId`, `actorRole`, `action`, `entityType`, `entityId`, `source`, `fromDate`, `toDate`, `search`, `page`, `size`, `sort`; `PUT`/`PATCH`/`DELETE` rejected with `405`)

---

## 4. Requirement Traceability Matrix

> **Traceability Limitation Note:** No standalone official hackathon problem-statement document was present in the parent workspace directory. Therefore, this matrix maps mandatory requirements directly against the ReliefLink Modules 1–12 specifications implemented and verified in this repository.

| Module | Core Requirement | Backend Implementation | Frontend Route / Page | Verification | Status |
|---|---|---|---|---|---|
| M1 Foundation | Spring Boot + MySQL + React/Vite foundation | `ReliefLinkApplication`, `AppConfig`, `pom.xml`, `.env.example` | `App.jsx`, `MainLayout.jsx`, `HomePage.jsx`, `NotFoundPage.jsx` | `mvnw clean package`, `vite build` | Verified |
| M2 Auth & RBAC | 4 roles (`ADMIN`, `COORDINATOR`, `PARTNER`, `VOLUNTEER`), active check, BCrypt, stateless JWT | `AuthController`, `AuthServiceImpl`, `SecurityConfig`, `JwtService`, `DataInitializer` | `/login`, `/register`, `/profile`, `/unauthorized`, `AuthContext.jsx` | `AuthControllerIntegrationTest`, `AdminAndRoleSeparationIntegrationTest`, `AuthModule.test.jsx` | Verified |
| M3 Partner Mgmt | One-org-per-partner, Admin verification, Coordinator verified-only read | `PartnerProfileController`, `AdminPartnerController`, `CoordinatorPartnerController` | `/partner/organization*`, `/admin/organizations*`, `/coordinator/partners*` | `PartnerOrganizationIntegrationTest`, `PartnerModule.test.jsx` | Verified |
| M4 Needs Mgmt | Community needs CRUD, verification, priority, auto-expiry | `AidNeedController`, `AidNeedServiceImpl`, `NeedVerificationServiceImpl`, `NeedExpiryServiceImpl` | `/coordinator/needs`, `/create`, `/:id`, `/:id/edit` | `AidNeedIntegrationTest`, `NeedModule.test.jsx` | Verified |
| M5 Offers Mgmt | Verified-partner offer publish/edit/withdraw/expiry | `PartnerOfferController`, `CoordinatorOfferController`, `ResourceOfferServiceImpl`, `ResourceOfferExpiryServiceImpl` | `/partner/offers/*`, `/coordinator/offers/*` | `ResourceOfferIntegrationTest`, `OfferModule.test.jsx` | Verified |
| M6 Matching & Allocation | Rule-based matching, partial allocation, pessimistic locks, centralized accounting | `ResourceMatchingController`, `CoordinatorAllocationController`, `PartnerAllocationController`, `AllocationServiceImpl`, `QuantityAccountingServiceImpl` | `/coordinator/matching/*`, `/coordinator/allocations/*`, `/partner/allocations/*` | `AllocationAndMatchingIntegrationTest`, `FinalIntegrationAndConcurrencyTest`, `AllocationModule.test.jsx` | Verified |
| M7 Dispatch | Volunteer assignment, schedule overlap guard, accept/decline, reassign/replan | `CoordinatorDispatchController`, `CoordinatorVolunteerController`, `VolunteerTaskController`, `DispatchServiceImpl`, `VolunteerTaskServiceImpl` | `/coordinator/dispatch/*`, `/coordinator/volunteers`, `/volunteer/tasks/*` | `DispatchAndVolunteerIntegrationTest`, `DispatchModule.test.jsx` | Verified |
| M8 Delivery & Fulfilment | Pickup, delivery reporting, 6-digit BCrypt ack code, proof upload, manual review | `VolunteerDeliveryController`, `CoordinatorDeliveryController`, `PartnerContributionController`, `DeliveryServiceImpl`, `AcknowledgementServiceImpl`, `DeliveryProofServiceImpl`, `FulfilmentServiceImpl` | `/volunteer/tasks/:id`, `/coordinator/deliveries/*`, `/partner/contributions` | `DeliveryAndFulfilmentIntegrationTest`, `DeliveryModule.test.jsx` | Verified |
| M9 Dashboards | Database-derived role dashboards & KPIs (Admin + area-scoped Coordinator) | `AdminController`, `AdminDashboardServiceImpl`, `CoordinatorDashboardController`, `PartnerDashboardController`, `VolunteerDashboardController` | `/admin/dashboard`, `/coordinator/dashboard`, `/partner/dashboard`, `/volunteer/dashboard` | `RoleDashboardsIntegrationTest`, `AdminAndRoleSeparationIntegrationTest`, `DashboardModule.test.jsx` | Verified |
| M10 Reports & Analytics | 12 analytical reports, SDG indicators, UTF-8 CSV exports | `AdminReportController`, `ReportController`, `PartnerReportController`, `ReportServiceImpl`, `ReportExportServiceImpl`, `CsvSupport` | `/admin/reports/*`, `/coordinator/reports/*`, `/partner/reports` | `ReportsAndAnalyticsIntegrationTest`, `ReportsModule.test.jsx` | Verified |
| M11 Notifications & Audit | Area-routed coordinator alerts, 6 scheduled reminders, immutable Admin audit | `NotificationController`, `AdminAuditController`, `NotificationServiceImpl`, `NotificationScheduler`, `AuditServiceImpl` | `NotificationBell`, `/notifications`, `/admin/audit` | `NotificationAndAuditIntegrationTest`, `NotificationAndAuditModule.test.jsx` | Verified |
| M12 Integration & Docs | Full 12-step E2E workflow, Concurrency C & E, 404 route, cleanup, live API check | `FinalIntegrationAndConcurrencyTest`, `GlobalExceptionHandler` | `NotFoundPage.jsx`, `FinalIntegrationModule.test.jsx` | 58 backend + 54 frontend tests + live JAR/Vite/MySQL check (Chrome DevTools unavailable) | Verified w/ documented browser note |
| M13 Admin & UX Polish | Admin role separation, Coordinator service-area isolation, unified dark-teal sidebar UI | `AdminController`, `AdminUserServiceImpl`, `CoordinatorAreaSupport` | `AuthenticatedLayout`, `Sidebar`, `TopHeader`, `WorkspaceTabs`, `/admin/*`, `/profile`, `/volunteer/history` | `AdminAndRoleSeparationIntegrationTest`, `AdminAndUxSimplification.test.jsx` | Verified |

---

## 5. Hackathon Demonstration Script (Repeatable 18-Step Flow)

1. Open `http://localhost:5173/` and point out the non-emergency coordination disclaimer in the footer.
2. Open `/register`, note that `COORDINATOR` is excluded from public sign-up, and register Partner (`demo.partner@relieflink.local`) and Volunteer (`demo.volunteer@relieflink.local`).
3. Log in as Partner -> `/partner/organization/register` -> create `"Demo Hope NGO"` (`Area: Demonstration Area A`) -> note status `PENDING` and blocked offer publishing.
4. Log in as Coordinator (`COORDINATOR_EMAIL` configured in `.env`) -> open **Notification Bell** -> inspect `"New partner organization registered"` -> go to `/coordinator/partners` -> approve organization (`VERIFIED`).
5. Log in briefly as Partner (or show partner session) -> confirm `PARTNER_VERIFIED` notification and publish a `150 KG` `FOOD` offer (`Rice`, `Demonstration Area A`).
6. As Coordinator -> `/coordinator/needs/create` -> create `100 KG` `FOOD` need (`Rice`, `Demonstration Area A`) -> verify to `OPEN`.
7. Go to `/coordinator/matching` -> select the need -> point out deterministic ranking (same-area + full coverage) -> allocate `60 KG` (`Need: 60 reserved / 40 allocatable / 0 verified delivered; Offer: 90 remaining`).
8. Go to `/coordinator/dispatch/create` -> assign `60 KG` allocation to the Demo Volunteer -> verify volunteer receives `TASK_ASSIGNED` notification.
9. As Volunteer -> `/volunteer/tasks` -> Accept task -> Confirm Pickup (`PICKED_UP`) -> Record Delivery `60 KG` (`DELIVERED`). Show Need remains `OPEN` with `0 KG` verified fulfilment before verification.
10. As Coordinator -> `/coordinator/deliveries` -> generate single-use 6-digit acknowledgement code (`Cache-Control: no-store`, BCrypt-hashed in DB).
11. As Volunteer -> enter the 6-digit acknowledgement code -> delivery becomes `CONFIRMED`, allocation `FULFILLED`, and Need `PARTIALLY_FULFILLED` (`60%`).
12. Repeat allocation (`40 KG`), dispatch, pickup, delivery, and verification -> Need reaches `FULFILLED` (`100%`, `2` verified deliveries, `50 KG` offer remaining).
13. Show **Coordinator Dashboard** (`/coordinator/dashboard`), **Partner Dashboard** (`/partner/dashboard`), and **Volunteer Dashboard** (`/volunteer/dashboard`) reflecting consistent real-time numbers.
14. Open `/coordinator/reports` -> inspect Overview, Category (`FOOD`), Area (`Demonstration Area A`), Impact (SDG disclaimer), and export CSV.
15. Open **Notification Bell** -> navigate to `/notifications` -> filter `UNREAD`, mark items read (`readAt` recorded without resolving underlying alerts).
16. Open `/coordinator/audit` -> filter by `USER` / `SYSTEM` source, inspect event details modal, and download Audit CSV.
17. Highlight security: backend role guards (`403`), ownership isolation, BCrypt hashes, no-store headers, CSV formula prefix neutralization, and upload path isolation.
18. Explain over-allocation prevention: `READ_COMMITTED` + deterministic pessimistic row locks (`AidNeed` -> `ResourceOffer` -> `Allocation` -> `DispatchTask` -> `DeliveryProof`) + optimistic `@Version`.

### Manual Browser Verification Checklist (When Automated Chrome DevTools Is Unavailable)
1. Start MySQL (`relieflink` schema created), start backend (`.\mvnw.cmd spring-boot:run`), start frontend (`npm run dev`).
2. Walk steps 1–18 above in Chrome/Edge (`http://localhost:5173/`).
3. Test responsive layouts in Browser DevTools (`375x812` mobile, `768x1024` tablet, `1366x768` desktop), verifying wrapped Navbar links, Notification dropdown boundaries, table horizontal scroll, Recharts resizing, zero Console errors, and zero unexpected 4xx/5xx network responses.

---

## 6. Technical Explanation Reference (Grounded in Source Code)

- **Why Spring Boot + React + MySQL:** Spring Boot `4.2.0` provides declarative transactions, Spring Security RBAC, JPA/Hibernate persistence, Bean Validation, and `@Scheduled` jobs; React 19 + Vite 6 delivers fast SPA role workspaces; MySQL 8.0 InnoDB enforces relational foreign keys, unique constraints, and pessimistic row locks (`SELECT ... FOR UPDATE`).
- **JWT & Role Authorization:** `AuthServiceImpl` authenticates credentials via `AuthenticationManager` + `BCryptPasswordEncoder` and signs HMAC-SHA256 tokens in `JwtService`. `JwtAuthenticationFilter` populates `SecurityContextHolder` per stateless request, while `SecurityConfig` URL matchers and `@PreAuthorize` method annotations enforce `COORDINATOR`, `PARTNER`, and `VOLUNTEER` access independently of frontend hidden links.
- **Over-Allocation & Concurrency Control:** `AllocationServiceImpl`, `DispatchServiceImpl`, `ResourceOfferServiceImpl`, `AidNeedServiceImpl`, `DeliveryServiceImpl`, `AcknowledgementServiceImpl`, and `DeliveryProofServiceImpl` execute mutations inside `@Transactional(isolation = Isolation.READ_COMMITTED)` while acquiring `PESSIMISTIC_WRITE` locks in strict deterministic order (`AidNeed -> ResourceOffer -> Allocation -> DispatchTask -> DeliveryProof`) to eliminate deadlocks and stale InnoDB `REPEATABLE_READ` snapshots. `@Version` provides secondary optimistic locking.
- **Centralized Quantity Accounting:** `QuantityAccountingServiceImpl` computes `activeReservedQuantity` (allocations in active states excluding `CANCELLED` and verified `FULFILLED`) and `verifiedDeliveredQuantity` (`AllocationStatus.FULFILLED` or `DeliveryProof.verificationStatus == VERIFIED`), ensuring physical delivery alone never increments verified fulfilment.
- **Notification Deduplication:** Event notifications run in the caller's transaction (`existsByRecipientIdAndEventKey`), so rolled-back requests never emit notifications; scheduled reminders execute per notification inside `TransactionTemplate(PROPAGATION_REQUIRES_NEW)` catching `DataIntegrityViolationException` against `uk_notif_recipient_event_key(recipient_id, event_key)`.
- **Privacy & CSV Security:** `User.passwordHash`, `DeliveryProof.acknowledgementCodeHash`, and exact beneficiary home addresses/national IDs are never collected or serialized into DTOs, notifications, audit entries, or exports. `CsvSupport` escapes RFC-4180 cells and prepends `'` to untrusted strings starting with `=`, `+`, `-`, `@`, `\t`, or `\r`.
