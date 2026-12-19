# ReliefLink

> **Interactive Project Handbook & Documentation** — Use the quick-jump bar below, click any **▶ Expand** section to explore workflows, endpoints, and timeline commits, and follow the setup checklist to run the full stack locally.

[![Java](https://img.shields.io/badge/Java-27%20(target%2017)-orange)](#4-technology-stack--verified-versions)
[![Spring Boot](https://img.shields.io/badge/Spring%20Boot-4.2.0-brightgreen)](#4-technology-stack--verified-versions)
[![React](https://img.shields.io/badge/React-19.0.0%20%2B%20Vite%206-61dafb)](#4-technology-stack--verified-versions)
[![MySQL](https://img.shields.io/badge/MySQL-8.0-4479a1)](#8-interactive-setup--run-checklist)
[![Backend Tests](https://img.shields.io/badge/Backend%20Tests-63%20Passing-success)](#10-verified-test-results--current-status)
[![Frontend Tests](https://img.shields.io/badge/Frontend%20Tests-59%20Passing-success)](#10-verified-test-results--current-status)

ReliefLink is a full-stack, non-emergency **Disaster Resource Coordination Platform** connecting **Administrators**, **Field Coordinators**, **Partner Organizations (NGOs)**, and **Volunteers** to verify community resource needs, vet NGO certificates, publish resource offers, match and reserve quantities without over-allocation, coordinate field dispatches, verify deliveries via acknowledgement codes or evidence review, monitor live role-based dashboards and reports, and maintain immutable audit logs and notifications.

> [!IMPORTANT]
> **Non-Emergency Safety Notice:** ReliefLink is intended strictly for non-emergency humanitarian resource coordination and is **not** a replacement for official emergency services. Immediate threats to life or safety must always be directed to official emergency services.

---

### Quick Navigation

[What Happened (Timeline)](#-1-what-happened-up-to-now-development-timeline) · [Role Workflows](#-2-interactive-role-workflows-4-roles) · [Architecture & Lifecycle](#-3-system-architecture--operational-lifecycle) · [Tech Stack](#-4-technology-stack--verified-versions) · [Folder Structure](#-5-project-folder-structure) · [Business & Accounting Rules](#-6-core-workflows--quantity-accounting) · [API Explorer](#-7-interactive-rest-api-explorer-28-controllers) · [Run & Setup Checklist](#-8-interactive-setup--run-checklist) · [Real-Time GPS Tracking](#-9-real-time-gps-delivery-tracking) · [Security & SDG](#-10-security-privacy--sdg-alignment) · [Verified Status & Notes](#-11-verified-test-results--current-status)

---

## 📜 1. What Happened Up to Now (Development Timeline)

Everything built and committed across **17 commits** (`a99ac39` → `85fc47a`) is summarized below. Click any phase to inspect what was implemented.

| Milestone / Stage | Commit(s) | Status | Key Outcome |
|---|---|---|---|
| **Modules 1–12:** Core Platform | `a99ac39` → `01f2177` | ✅ Completed | Foundation, JWT Auth, Partners, Needs, Offers, Matching/Allocation, Dispatch, Delivery Proof, Dashboards, 12 Reports + CSV, Notifications + Scheduler, Audit History, Concurrency & E2E tests |
| **Phase 13:** Admin Separation & UX Simplification | `510fdbd` | ✅ Completed | Separated `ADMIN` from `COORDINATOR`, added area-scoping (`assignedAreas`), collapsible role sidebar shell, and workflow steppers |
| **Hotfix:** Legacy User Preservation & Notification Column | `d272044` | ✅ Completed | Preserved pre-existing user logins (`is_active` default `true`) and widened `notifications.type` column |
| **Enhancement 1:** Public Field Coordinator Registration | `c5ff590` | ✅ Completed | Added public `COORDINATOR` registration with `preferredServiceArea` (`PENDING` status), `/coordinator/status` screen, and Admin Pending/Approved/Rejected tabs + area assignment |
| **Hotfix:** Dashboard Preview & Report Filters | `7709f27` | ✅ Completed | Fixed `AdminDashboard` preview fields and report filter mount state |
| **Enhancement 2:** NGO Certificate Upload & Admin Review | `85fc47a` | ✅ Completed | Added NGO certificate number + PDF/PNG/JPG upload (max 5 MB) during organization registration, Admin certificate viewer, and `403` offer-publication lock until `VERIFIED` |

<details>
<summary><strong>▶ Expand Full Chronological History (All 17 Commits & Module Breakdown)</strong></summary>

1. **`a99ac39` — Module 1: Project Foundation:** Configured Java 27 + Spring Boot 4.2.0 Maven project, MySQL `relieflink` schema, React + Vite + Bootstrap frontend, `/api/health` endpoint, CORS, and `.gitignore`.
2. **`24cbd86` — Module 2: Authentication & Authorization:** Stateless HMAC-SHA256 JWT auth (`JwtService`, `JwtAuthenticationFilter`), BCrypt password hashing, `/api/auth/register|login|me`, and role-guarded React routes.
3. **`b05667a` — Module 3: Partner Organization Management:** `PartnerOrganization` 1:1 with `PARTNER` user, organization profile CRUD, `PENDING / VERIFIED / REJECTED` lifecycle, and resubmission.
4. **`2aff0e6` — Module 4: Community Needs Management:** `AidNeed` entity (`FOOD`, `WATER`, `CLOTHING`, `SHELTER`, `HYGIENE`, `MEDICAL_SUPPLIES`, `OTHER`), fractional vs integer unit rules (`KG`/`LITRE` vs `PACKET`/`PIECE`/`KIT`/`BOX`/`UNIT`), coordinator verification, and automatic expiry scheduler.
5. **`6717b91` — Module 5: Resource Offer Management:** `ResourceOffer` entity with `@Version` optimistic locking, verified-partner guard, offer editing/withdrawal, and expiry scheduler.
6. **`5a04579` — Module 6: Resource Matching & Allocation:** Deterministic matching prioritized by area and full coverage under `READ_COMMITTED` + pessimistic locking (`AidNeed` → `ResourceOffer`), partial allocations, and cancellation accounting.
7. **`37e7aaf` — Module 7: Dispatch & Volunteer Management:** `DispatchTask` lifecycle (`ASSIGNED`, `ACCEPTED`, `DECLINED`, `PICKED_UP`, `DELIVERED`, `CONFIRMED`, `CANCELLED`), reassign/reschedule/cancel/replan, volunteer workload, and overdue detection.
8. **`dc48493` — Module 8: Delivery & Verified Fulfilment:** `DeliveryProof`, BCrypt-hashed single-use 6-digit recipient acknowledgement codes (cooldown + attempt limits), multipart delivery evidence upload (`EVIDENCE_STORAGE_DIR`), discrepancy reporting, and coordinator manual review.
9. **`68dacce` — Module 9: Role-Based Dashboards:** Live database-backed KPI dashboards and Recharts visualizations for each role with manual refresh and polling.
10. **`67ed229` — Module 10: Reports & Analytics:** 12 operational, fulfilment, partner contribution, volunteer activity, trend, and SDG-aligned impact reports with pagination, allowlisted sorting, and OWASP formula-safe CSV exports.
11. **`f46cf2a` — Module 11: Notifications & Audit History:** Persistent `Notification` + `NotificationBell` polling + 6 scheduled reminder triggers (`REQUIRES_NEW` + unique `event_key`), and immutable `AuditEvent` records (`USER` & `SYSTEM`) with Admin CSV export.
12. **`01f2177` — Module 12: Final Integration & Testing:** Cross-module concurrency tests, end-to-end verification, and full documentation in [docs/ARCHITECTURE_API_AND_DEMO.md](docs/ARCHITECTURE_API_AND_DEMO.md).
13. **`510fdbd` — Admin Role Separation & UX Simplification:** Introduced dedicated `ADMIN` role, transferred partner verification/system-wide oversight/audit exports from Coordinators to Admin, enforced coordinator `assignedAreas`, and replaced crowded navbars with unified role-grouped sidebar navigation.
14. **`d272044` — Database Upgrade Compatibility Fix:** Preserved active legacy accounts (`is_active = 1`) and widened `notifications.type` for new event types.
15. **`c5ff590` — Public Field Coordinator Registration:** Opened `/register` for `COORDINATOR` with `preferredServiceArea`, gated pending/rejected coordinators to `/coordinator/status` (`CoordinatorAccountStatusPage` + resubmission), and added Admin approval/rejection + area assignment tabs.
16. **`7709f27` — Admin Dashboard & Reports UI Fix:** Aligned `AdminDashboard` summary fields and fixed report filter state mounting.
17. **`85fc47a` — NGO Certificate Submission & Admin Verification:** Added `certificateNumber`, `certificateFileName`, `certificateContentType`, and `@JsonIgnore certificateStoragePath` to `PartnerOrganization`; enforced PDF/PNG/JPG (`<= 5 MB`, magic-byte + UUID + path-traversal validated) certificate upload on `POST /api/partners` (multipart) and `POST /api/partners/me/certificate`; added Admin certificate download (`GET /api/admin/partners/{id}/certificate`); and kept `403` offer-publication gating until Admin approves.

</details>

[↑ Back to top](#relieflink)

---

## 👥 2. Interactive Role Workflows (4 Roles)

Click a role below to expand its exact permissions, UI routes, and lifecycle journey.

<details>
<summary><strong>🛡️ ADMIN (System Administrator)</strong> — Governance, User Activation, Coordinator Approvals & NGO Certificate Review</summary>

- **Provisioning:** Seeded via environment variables (`ADMIN_NAME`, `ADMIN_EMAIL`, `ADMIN_PASSWORD`) on startup (`dev` profile). Public registration of `ADMIN` is blocked (`403`).
- **Core Capabilities:**
  - Manage all users (`Activate` / `Deactivate` with safeguard protecting the last active Admin and active commitments).
  - Review **Field Coordinators** across **Pending / Approved / Rejected** tabs, approve or reject with reason, and assign `assignedAreas`.
  - Review **Partner Organizations** and inspect their uploaded **Issued NGO Certificate** (`View Issued Certificate`) before approving (`VERIFIED`) or rejecting with remarks (`REJECTED`).
  - Access system-wide KPIs (`/admin/dashboard`), 13 report endpoints (`/api/admin/reports/**`), and immutable audit history + CSV export (`/admin/audit`).
- **UI Routes:** `/admin/dashboard`, `/admin/users`, `/admin/organizations`, `/admin/organizations/:id`, `/admin/coordinators`, `/admin/reports`, `/admin/audit`.

</details>

<details>
<summary><strong>🧭 COORDINATOR (Field Coordinator)</strong> — Area-Scoped Needs, Matching, Dispatches & Delivery Review</summary>

- **Onboarding:** Can register publicly at `/register` with **Preferred Service Area** (`PENDING` status) or be created directly by Admin. Pending/rejected coordinators can sign in to view `/coordinator/status` and resubmit preferences, while operational APIs remain blocked until Admin approves and assigns `assignedAreas`.
- **Core Capabilities (Strictly scoped to `assignedAreas`):**
  - Register, verify (`PENDING → OPEN`), reject, edit, and cancel Community Needs.
  - Read `VERIFIED` partner profiles and discover active Resource Offers.
  - Match compatible offers and create/cancel acid-safe `Allocation` reservations.
  - Assign volunteers (`DispatchTask`), reassign/reschedule/replan/cancel pre-pickup dispatches, and monitor overdue tasks.
  - Generate 6-digit recipient acknowledgement codes and confirm or reject delivery evidence (`DELIVERED → CONFIRMED`).
- **UI Routes:** `/coordinator/status`, `/coordinator/dashboard`, `/coordinator/needs`, `/coordinator/offers`, `/coordinator/matching`, `/coordinator/allocations`, `/coordinator/dispatch`, `/coordinator/volunteers`, `/coordinator/deliveries`, `/coordinator/partners`, `/coordinator/reports`.

</details>

<details>
<summary><strong>🏢 PARTNER (Partner Organization / NGO)</strong> — Certificate Verification & Resource Offer Management</summary>

- **Onboarding & Verification Flow:**
  1. Register user account (`PARTNER` role) at `/register` and sign in at `/login`.
  2. Register organization at `/partner/organization/register` with **NGO Certificate Number** and **Issued NGO Certificate (PDF, PNG, JPG, max 5 MB)** → status starts as **`PENDING`**.
  3. While `PENDING` or `REJECTED`, the Partner can sign in, view organization status/remarks, view/replace their certificate, and resubmit if rejected — **publishing Resource Offers is blocked (`403 Forbidden`)**.
  4. Once **Admin** reviews the certificate and approves (`VERIFIED`), **Publish Resource Offer** unlocks and `name`, `type`, `serviceArea`, and `certificateNumber` lock against edits.
- **Core Capabilities:** Publish/update/withdraw Resource Offers, track allocations & verified contributions, and inspect/export partner reports.
- **UI Routes:** `/partner/dashboard`, `/partner/organization`, `/partner/organization/register`, `/partner/offers`, `/partner/offers/create`, `/partner/allocations`, `/partner/contributions`, `/partner/reports`.

</details>

<details>
<summary><strong>🚚 VOLUNTEER (Field Volunteer)</strong> — Task Execution, Pickup, Delivery & Verification Proof</summary>

- **Onboarding:** Publicly registers at `/register` with `VOLUNTEER` role.
- **6-Step Field Execution Flow:**
  1. Review assigned tasks (`/volunteer/tasks`) and **Accept** or **Decline** (with reason).
  2. Confirm **Pickup** (`ACCEPTED → PICKED_UP`).
  3. Record physical **Delivery** (`PICKED_UP → DELIVERED`) and log any discrepancy if needed.
  4. Enter the recipient's 6-digit **Acknowledgement Code** **or** upload multipart delivery evidence / request Coordinator manual review.
  5. Track verified completion (`CONFIRMED`) in personal dashboard and **Completed Delivery History** (`/volunteer/history`).
- **UI Routes:** `/volunteer/dashboard`, `/volunteer/tasks`, `/volunteer/tasks/:id`, `/volunteer/history`.

</details>

[↑ Back to top](#relieflink)

---

## 🏗️ 3. System Architecture & Operational Lifecycle

### Layered Architecture

```mermaid
flowchart LR
    Frontend["React 19 + Vite Frontend (Port 5173)"] -->|Bearer JWT + JSON / Multipart| Security["Spring Security + JwtAuthenticationFilter"]
    Security --> Controllers["28 REST Controllers (com.relieflink.controllers)"]
    Controllers --> Services["Business, Certificate, Accounting, Dashboard, Report, Notification & Audit Services"]
    Services --> Repos["9 Spring Data JPA Repositories"]
    Repos --> MySQL[("MySQL 8.0 (relieflink)")]
```

### End-to-End Humanitarian Coordination Flow

```mermaid
flowchart TD
    PReg["Partner Registers User + Org + NGO Certificate (PENDING)"] -->|"Admin Reviews Certificate"| PVer{"Admin Decision"}
    PVer -->|"Approve (VERIFIED)"| Offer["Partner Publishes Resource Offer"]
    PVer -->|"Reject (REJECTED)"| PResubmit["Partner Updates & Resubmits"] --> PReg

    Coord["Field Coordinator Registers Need (Area-Scoped)"] -->|"Coordinator Verifies (OPEN)"| Match["Deterministic Matching & Allocation (RESERVED)"]
    Offer --> Match
    Match -->|"Coordinator Assigns Volunteer"| Disp["Dispatch Task (ASSIGNED -> ACCEPTED -> PICKED_UP -> DELIVERED)"]
    Disp -->|"6-Digit Ack Code OR Coordinator Proof Review"| Conf["Dispatch CONFIRMED & Allocation FULFILLED"]
```

<details>
<summary><strong>▶ Expand Database Entity Relationship Diagram (9 Core Tables)</strong></summary>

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

</details>

[↑ Back to top](#relieflink)

---

## 🛠️ 4. Technology Stack & Verified Versions

| Layer | Technologies & Verified Versions |
|---|---|
| **Java / Build** | Java `27.0.1.1` (`pom.xml` `<java.version>17</java.version>`), Maven Wrapper (`mvnw.cmd` / `mvnw`), Lombok |
| **Backend** | Spring Boot `4.2.0` (`spring-boot-starter-webmvc`, `data-jpa` / Hibernate ORM `7.4.15.Final`, `security`, `validation`, `devtools`), JJWT `0.12.6`, `BCryptPasswordEncoder` |
| **Database** | MySQL `8.0.46` (`relieflink` runtime schema; `relieflink_test` isolated test schema) |
| **Frontend** | Node.js `v22.16.0`, npm `10.9.2`, React `19.0.0`, Vite `6.4.6` (`package.json` `6.2.0`), React Router `7.4.0`, Axios `1.8.4`, Bootstrap `5.3.3`, Recharts `2.15.1` |
| **Testing** | JUnit 5 + Spring MockMvc (14 test suites), Vitest `5.1.2` + React Testing Library `16.3.3` (12 test files) |

[↑ Back to top](#relieflink)

---

## 📂 5. Project Folder Structure

<details>
<summary><strong>▶ Expand Backend & Frontend Directory Map (28 Controllers, 9 Repositories, Role Pages)</strong></summary>

### Backend (`src/main/java/com/relieflink/`)
- `ReliefLinkApplication.java` — Spring Boot entrypoint
- `config/` — `AppConfig` (CORS, `@EnableScheduling`, `Clock`), `DataInitializer` (`dev` profile Admin & optional Coordinator seeding)
- `controllers/` (`28` controllers):
  - **Core & Auth:** `HealthController`, `AuthController`, `RoleAccessController`, `NotificationController`
  - **Admin:** `AdminController`, `AdminPartnerController`, `AdminReportController`, `AdminAuditController`
  - **Coordinator:** `CoordinatorRegistrationController`, `CoordinatorPartnerController`, `AidNeedController`, `CoordinatorOfferController`, `ResourceMatchingController`, `CoordinatorAllocationController`, `CoordinatorDispatchController`, `CoordinatorVolunteerController`, `CoordinatorDeliveryController`, `CoordinatorDashboardController`, `ReportController`
  - **Partner:** `PartnerProfileController`, `PartnerOfferController`, `PartnerAllocationController`, `PartnerContributionController`, `PartnerDashboardController`, `PartnerReportController`
  - **Volunteer:** `VolunteerTaskController`, `VolunteerDeliveryController`, `VolunteerDashboardController`
- `dto/`, `exceptions/` (`GlobalExceptionHandler`), `models/` (`User`, `PartnerOrganization`, `AidNeed`, `ResourceOffer`, `Allocation`, `DispatchTask`, `DeliveryProof`, `Notification`, `AuditEvent`, `CoordinatorAreaSupport`), `repos/` (`9` JPA repositories), `security/` (`SecurityConfig`, `JwtService`, `JwtAuthenticationFilter`, `CustomUserDetailsService`), `services/`

### Frontend (`frontend/src/`)
- `api/` — `axiosInstance.js`, `axiosClient.js`, and API modules (`adminApi`, `authApi`, `partnerApi`, `needApi`, `offerApi`, `matchingApi`, `allocationApi`, `dispatchApi`, `volunteerApi`, `deliveryApi`, `dashboardApi`, `reportApi`, `notificationApi`, `auditApi`, `healthApi`)
- `components/` — `layout/` (`AuthenticatedLayout`, collapsible `Sidebar`, `TopHeader`, `WorkspaceTabs`), `Navbar`, `OrganizationForm`, `OfferForm`, `ConfirmModal`, status/badge components, `reports/`, `notifications/NotificationBell`
- `context/` — `AuthContext.jsx`, `NotificationContext.jsx`
- `layouts/` — `MainLayout.jsx`
- `pages/` — `HomePage`, `NotFoundPage`, `auth/*`, `profile/UserProfilePage`, `admin/*`, `coordinator/*`, `partner/*`, `volunteer/*`, `notifications/NotificationsPage`
- `routes/` — `AppRoutes.jsx`, `ProtectedRoute.jsx`, `RoleBasedRoute.jsx`

</details>

[↑ Back to top](#relieflink)

---

## ⚙️ 6. Core Workflows & Quantity Accounting

<details>
<summary><strong>▶ Expand Categories, Units, Allocation Math & Scheduler Rules</strong></summary>

1. **Resource Categories & Measurement Units:**
   - **Categories:** `FOOD`, `WATER`, `CLOTHING`, `SHELTER`, `HYGIENE`, `MEDICAL_SUPPLIES`, `OTHER`
   - **Units:** Fractional quantities allowed for `KG`, `LITRE`; whole integers enforced for `PACKET`, `PIECE`, `KIT`, `BOX`, `UNIT`.
2. **Centralized Quantity Accounting (Modules 6 & 8):**
   - `activeReservedQuantity` = sum of `Allocation.allocatedQty` in `RESERVED`, `PROPOSED`, `CONFIRMED`, `DISPATCHED`, or unverified `DELIVERED`
   - `verifiedDeliveredQuantity` = sum of `Allocation.allocatedQty` in `FULFILLED` (or `DELIVERED` with verified `DeliveryProof`)
   - `remainingUnfulfilledQuantity = max(0, totalQuantity - verifiedDeliveredQuantity)`
   - `remainingAllocatableQuantity = max(0, totalQuantity - activeReservedQuantity - verifiedDeliveredQuantity)`
3. **NGO Certificate & Evidence File Validation:**
   - Accepts **PDF, PNG, JPG/JPEG** up to **5 MB** (`CERTIFICATES_MAX_FILE_BYTES` / `EVIDENCE_MAX_FILE_BYTES`), validated by MIME type, extension, magic bytes, UUID filename storage, and path-traversal guards.
4. **Schedulers (`@EnableScheduling`):**
   - `NeedExpiryServiceImpl` & `ResourceOfferExpiryServiceImpl` expire overdue items under `SYSTEM` audit attribution.
   - `NotificationScheduler` checks 6 time-based triggers (`NEED_EXPIRING`, `OFFER_EXPIRING`, `PICKUP_REMINDER`, `DELIVERY_REMINDER`, `TASK_OVERDUE`, `VERIFICATION_OVERDUE`) using `REQUIRES_NEW` transactions + `(recipient_id, event_key)` deduplication.

</details>

[↑ Back to top](#relieflink)

---

## 🔌 7. Interactive REST API Explorer (28 Controllers)

Click any domain below to view its live REST endpoints.

<details>
<summary><strong>🔑 Authentication, Health & Coordinator Registration Status</strong></summary>

| Method | Endpoint | Access | Description |
|---|---|---|---|
| `GET` | `/api/health` | Public | Application health & timestamp |
| `POST` | `/api/auth/register` | Public | Register `COORDINATOR` (with `preferredServiceArea`), `PARTNER`, or `VOLUNTEER` |
| `POST` | `/api/auth/login` | Public | Authenticate and issue JWT |
| `GET` | `/api/auth/me` | Authenticated | Return current user profile & status |
| `GET` | `/api/coordinator/registration/status` | `COORDINATOR` | View coordinator approval status/remarks |
| `POST` | `/api/coordinator/registration/resubmit` | `COORDINATOR` | Resubmit rejected coordinator request |

</details>

<details>
<summary><strong>🛡️ Admin Governance, NGO Review, Reports & Audit</strong></summary>

| Method | Endpoint | Access | Description |
|---|---|---|---|
| `GET` | `/api/admin/dashboard` | `ADMIN` | System-wide operational summary |
| `GET` / `GET /{id}` | `/api/admin/users` | `ADMIN` | List/search users & details |
| `PATCH` | `/api/admin/users/{id}/activate` · `deactivate` | `ADMIN` | Activate or deactivate eligible user |
| `GET` / `POST` | `/api/admin/coordinators` | `ADMIN` | List coordinators (tabbed) / create coordinator |
| `PATCH` | `/api/admin/coordinators/{id}/approve` · `reject` | `ADMIN` | Approve or reject coordinator registration |
| `PUT` | `/api/admin/coordinators/{id}/areas` | `ADMIN` | Assign authorized service areas |
| `GET` | `/api/admin/partners` · `/{id}` | `ADMIN` | List/filter partner organizations & details |
| `GET` | `/api/admin/partners/{id}/certificate` | `ADMIN` | Download/view uploaded NGO certificate |
| `PATCH` | `/api/admin/partners/{id}/approve` · `reject` | `ADMIN` | Verify (`VERIFIED`) or reject (`REJECTED`) NGO |
| `GET` | `/api/admin/reports/{reportType}` · `/export` | `ADMIN` | All 12 analytical reports + CSV export |
| `GET` | `/api/admin/audit` · `/{id}` · `/export` | `ADMIN` | Search immutable audit events + CSV export |

</details>

<details>
<summary><strong>🏢 Partner Organization, NGO Certificate, Offers & Contributions</strong></summary>

| Method | Endpoint | Access | Description |
|---|---|---|---|
| `POST` | `/api/partners` | `PARTNER` | Register org (JSON or multipart `data` + `certificate`) |
| `GET` / `PUT` | `/api/partners/me` | `PARTNER` | View or update own organization profile |
| `POST` / `GET` | `/api/partners/me/certificate` | `PARTNER` | Upload/replace or download own NGO certificate |
| `POST` | `/api/partners/me/resubmit` | `PARTNER` | Resubmit `REJECTED` organization to `PENDING` |
| `POST` / `GET` / `PUT` / `PATCH` | `/api/partner/offers/**` | `PARTNER` (`VERIFIED`) | Create, list, edit, or withdraw resource offers |
| `GET` | `/api/partner/allocations/**` · `/api/partner/contributions` | `PARTNER` | Track reserved allocations & verified contributions |
| `GET` | `/api/partner/dashboard` · `/api/partner/reports/**` | `PARTNER` | Partner KPIs & contribution/resource reports + CSV |

</details>

<details>
<summary><strong>🧭 Coordinator Operations (Needs, Matching, Allocations, Dispatch, Delivery & Reports)</strong></summary>

| Method | Endpoint | Access | Description |
|---|---|---|---|
| `POST` / `GET` / `PUT` / `PATCH` | `/api/coordinator/needs/**` | Approved `COORDINATOR` | Register, list, edit, verify, reject, or cancel needs |
| `GET` | `/api/coordinator/partners/**` · `/api/coordinator/offers/**` | Approved `COORDINATOR` | Read verified partners & discover offers |
| `GET` | `/api/coordinator/matching/needs` · `/needs/{needId}/offers` | Approved `COORDINATOR` | Prioritize needs & match compatible offers |
| `POST` / `GET` / `PATCH` | `/api/coordinator/allocations/**` | Approved `COORDINATOR` | Create or cancel resource allocations |
| `GET` / `POST` / `PATCH` | `/api/coordinator/dispatch/**` · `/volunteers/**` | Approved `COORDINATOR` | Create, reassign, reschedule, replan, or cancel tasks |
| `POST` / `GET` / `PATCH` | `/api/coordinator/deliveries/**` | Approved `COORDINATOR` | Generate ack codes, inspect evidence, confirm/reject proofs |
| `GET` | `/api/coordinator/dashboard` · `/api/reports/**` | Approved `COORDINATOR` | Area-scoped dashboard, 12 reports & CSV exports |

</details>

<details>
<summary><strong>🚚 Volunteer Tasks, Deliveries & Notifications</strong></summary>

| Method | Endpoint | Access | Description |
|---|---|---|---|
| `GET` / `PATCH` | `/api/volunteer/tasks` · `/{id}/accept` · `/{id}/decline` | `VOLUNTEER` | View assigned tasks & accept/decline |
| `PATCH` | `/api/volunteer/tasks/{id}/pickup` · `/{id}/deliver` | `VOLUNTEER` | Confirm pickup & report physical delivery |
| `POST` / `GET` | `/api/volunteer/tasks/{id}/acknowledge` · `proof` · `request-review` · `evidence` · `discrepancy` | `VOLUNTEER` | Submit ack code, upload evidence, or report discrepancy |
| `GET` | `/api/volunteer/dashboard` | `VOLUNTEER` | Volunteer dashboard KPIs & history |
| `GET` / `PATCH` | `/api/notifications/**` | Authenticated | List notifications, unread count, mark read / read-all |

</details>

[↑ Back to top](#relieflink)

---

## 🚀 8. Interactive Setup & Run Checklist

Check off each step as you configure and start the application locally:

- [ ] **Step 1 — Create MySQL Databases**

```sql
CREATE DATABASE IF NOT EXISTS relieflink;
CREATE DATABASE IF NOT EXISTS relieflink_test;
```

> If migrating a database originally created in early modules, see the non-destructive `ALTER TABLE` statements in the expandable block below.

<details>
<summary><strong>▶ Optional Legacy MySQL Schema Migration SQL</strong></summary>

```sql
ALTER TABLE aid_needs MODIFY COLUMN status VARCHAR(30) NOT NULL;
ALTER TABLE resource_offers MODIFY COLUMN status VARCHAR(30) NOT NULL;
ALTER TABLE allocations MODIFY COLUMN status VARCHAR(30) NOT NULL;
ALTER TABLE dispatch_tasks MODIFY COLUMN status VARCHAR(30) NOT NULL;
ALTER TABLE delivery_proofs MODIFY COLUMN acknowledgement_code_hash VARCHAR(255) NULL;
ALTER TABLE notifications MODIFY COLUMN type VARCHAR(50) NOT NULL;
ALTER TABLE users MODIFY COLUMN is_active BIT(1) NOT NULL DEFAULT b'1';
-- If pre-existing rows defaulted is_active to 0:
-- UPDATE users SET is_active = b'1' WHERE is_active = b'0';
```

</details>

- [ ] **Step 2 — Configure Environment Variables**

Review [.env.example](.env.example) and [frontend/.env.example](frontend/.env.example). Never commit real secrets.
Key variables include `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `JWT_SECRET`, `ADMIN_NAME`, `ADMIN_EMAIL`, `ADMIN_PASSWORD`, `EVIDENCE_STORAGE_DIR`, `CERTIFICATES_STORAGE_DIR`, and `VITE_API_BASE_URL` (`http://localhost:8080`).

- [ ] **Step 3 — Start Backend Server (Port `8080`)**

```powershell
cd ReliefLink_Project

$env:DB_USERNAME = "<your-mysql-username>"
$env:DB_PASSWORD = "<your-mysql-password>"
$env:JWT_SECRET = "<your-256-bit-jwt-secret-minimum-32-chars>"
$env:ADMIN_NAME = "ReliefLink System Admin"
$env:ADMIN_EMAIL = "admin@relieflink.org"
$env:ADMIN_PASSWORD = "<your-strong-admin-password>"

.\mvnw.cmd spring-boot:run
```

*(Or run the pre-built JAR: `java -jar target\relieflink-0.0.1-SNAPSHOT.jar`.)*

- [ ] **Step 4 — Start Frontend Server (Port `5173`)**

```powershell
cd ReliefLink_Project\frontend
npm ci        # first setup only
npm run dev
```

- [ ] **Step 5 — Open in Browser**
  - **Web App:** http://localhost:5173/ *(Login: `/login` · Register: `/register`)*
  - **Backend Health:** http://localhost:8080/api/health

<details>
<summary><strong>▶ Running from Spring Tools for Eclipse + Full Test & Build Commands</strong></summary>

### Spring Tools for Eclipse
1. **File → Import → Maven → Existing Maven Projects** → select `ReliefLink_Project`.
2. Verify JDK 27 and Lombok annotation processing are enabled.
3. Run `com.relieflink.ReliefLinkApplication` with `JWT_SECRET` (and `ADMIN_*` if seeding Admin) in **Run Configurations → Environment**.

### Build & Test Commands
```powershell
# Backend: compile + run all 14 integration/unit test suites against relieflink_test + build JAR
cd ReliefLink_Project
$env:DB_USERNAME = "<your-mysql-username>"
$env:DB_PASSWORD = "<your-mysql-password>"
.\mvnw.cmd clean package

# Frontend: Vitest suite + production build
cd ReliefLink_Project\frontend
npx vitest run --pool=vmThreads --maxWorkers=1
npm run build
```

</details>

[↑ Back to top](#relieflink)

---

## 📍 9. Real-Time GPS Delivery Tracking

ReliefLink provides permission-based, lifecycle-bound **Real-Time GPS Delivery Tracking** using the browser **HTML5 Geolocation API (`watchPosition`)**, **Spring WebSocket + STOMP** (`/ws/tracking`), **Leaflet + OpenStreetMap**, and **MySQL** persistence. GPS tracking provides operational visibility only and **never replaces** recipient acknowledgement codes or coordinator verification.

### Tracking Architecture

```mermaid
flowchart LR
    VolBrowser["Volunteer Device (navigator.geolocation.watchPosition via TrackingProvider)"] -->|"POST /api/volunteer/tasks/{id}/tracking/location (JWT + Throttled)"| RestCtrl["VolunteerTrackingController & LocationTrackingService"]
    RestCtrl -->|"Validate Bounds + Rate Limit + Haversine + Idempotent clientEventId"| MySQL[("tracking_sessions & tracking_locations")]
    RestCtrl -->|"After Transaction Commit"| WS["TrackingWebSocketService (/ws/tracking STOMP)"]
    WS -->|"JWT ChannelInterceptor + Area/Ownership Check -> /user/queue/tracking/{taskId}"| Viewers["Authorized Admin / Coordinator / Partner / Volunteer Leaflet Map"]
```

<details>
<summary><strong>▶ Tracking Lifecycle & Database Entities (tracking_sessions & tracking_locations)</strong></summary>

- **Lifecycle Rules (Server-Enforced):**
  - `ASSIGNED` / `DECLINED`: Tracking **NOT_STARTED**; no GPS collected or accepted.
  - `ACCEPTED`: Atomically creates active `TrackingSession` (`WAITING_FOR_LOCATION`); requests browser location permission after volunteer consent notice (`"Your location will be shared with authorized ReliefLink users while this delivery is active. Tracking automatically stops after delivery or cancellation."`).
  - `PICKED_UP`: Continues the **same** session and broadcasts updated delivery phase (`ACTIVE`).
  - `DELIVERED` / `CONFIRMED`: Immediately stops tracking (`COMPLETED`), clears `active_dispatch_task_id`, calls `clearWatch`, rejects any subsequent coordinates (`409 Conflict`), and preserves authorized route history.
  - `CANCELLED` / `REASSIGNED`: Closes the active session (`CANCELLED`), blocks further updates from the previous volunteer, and starts a new isolated session only when the newly assigned volunteer accepts.
  - **Pause / Signal Loss:** Volunteer pause sets `PAUSED` (never secretly restarted); prolonged silence triggers `SIGNAL_LOST` via `TrackingMaintenanceScheduler` without cancelling the delivery.
- **Database Tables:**
  - `tracking_sessions`: references `dispatch_tasks` (`ON DELETE CASCADE`) and `users` (volunteer), uses nullable unique `active_dispatch_task_id` to guarantee at most one active session per task in MySQL while keeping multiple historical sessions on reassignment, and stores `total_distance_meters`, `last_latitude`, `last_longitude`, `last_accuracy`, `last_location_at`, `stop_reason`, and `@Version`.
  - `tracking_locations`: stores `latitude`/`longitude` (`DECIMAL(10,7)`), `accuracy`, nullable `speed` and `heading`, `device_recorded_at`, `received_at`, `client_event_id` (unique per session), `sequence_number`, `segment_distance_meters`, and implausibility flags.

</details>

<details>
<summary><strong>▶ Role-Based Tracking Permissions, REST APIs & WebSocket Destinations</strong></summary>

| Role | Precise Live Map & Route History Scope | Privacy-Safe Overview Scope |
|---|---|---|
| **ADMIN** | All active & historical sessions | All deliveries |
| **COORDINATOR** | Deliveries within authorized `assignedAreas` | Out-of-area deliveries show reference, category, area & general status only |
| **PARTNER** | Deliveries carrying the organization's own allocated offers | Other organizations' deliveries show overview only |
| **VOLUNTEER** | Own assigned active deliveries (plus GPS transmission while `ACCEPTED`/`PICKED_UP`) | Unassigned deliveries show overview only |

**REST & WebSocket Endpoints:**
- `GET /api/tracking/deliveries` · `GET /api/tracking/deliveries/{taskId}` · `GET /api/tracking/deliveries/{taskId}/location` (`403` if outside scope) · `GET /api/tracking/deliveries/{taskId}/history` (`403` if outside scope, bounded/sampled)
- `GET /api/volunteer/tracking/sessions` · `POST /api/volunteer/tasks/{taskId}/tracking/location` · `pause` · `resume` · `permission-unavailable` · `heartbeat`
- **STOMP WebSocket:** `/ws/tracking` (authenticated via STOMP `CONNECT` `Authorization: Bearer <token>`, **never** query parameters; `SUBSCRIBE` checked on `/user/queue/tracking/{taskId}` & `/user/queue/tracking-status/{taskId}` via `TrackingChannelInterceptor`).

</details>

<details>
<summary><strong>▶ Tracking Configuration, Mobile HTTPS Setup, Privacy Retention & Browser Limitations</strong></summary>

**Tracking Properties ([application.properties](src/main/resources/application.properties) / [.env.example](.env.example)):**
```properties
relieflink.tracking.enabled=true
relieflink.tracking.update-interval-seconds=5
relieflink.tracking.stationary-heartbeat-seconds=15
relieflink.tracking.minimum-movement-meters=10
relieflink.tracking.delayed-threshold-seconds=15
relieflink.tracking.signal-lost-threshold-seconds=60
relieflink.tracking.history-retention-days=30
```

**Mobile HTTPS Development Setup:**
- Modern mobile browsers block `navigator.geolocation` on plain `http://<LAN-IP>` origins (only `localhost` and `https://` are treated as secure contexts).
- To test on a physical phone over LAN:
  1. Serve the Vite frontend over HTTPS (for example via a local reverse proxy like Caddy/nginx/mkcert terminating TLS on `https://<LAN-IP>:5173` and proxying `/api` and `/ws/tracking` to `localhost:8080`, or Spring Boot TLS with `WSS`).
  2. Set `CORS_ALLOWED_ORIGINS=http://localhost:5173,https://<LAN-IP>:5173` on the backend.
  3. Set `VITE_API_BASE_URL=https://<LAN-IP>:5173` (and optional `VITE_WS_BASE_URL=wss://<LAN-IP>:5173`) in `frontend/.env` so there are no mixed-content errors.

**Privacy, Retention & Honest Browser Limitations:**
- GPS data is collected **only** while a volunteer has an eligible active (`ACCEPTED` / `PICKED_UP`), non-paused delivery. Precise route points (`tracking_locations`) for completed/cancelled sessions older than **`30` days** (`history-retention-days`) are purged by `TrackingMaintenanceScheduler`, while non-sensitive audit/session summaries remain.
- **Browser Geolocation Limitations:** Because ReliefLink is a React web application (no native mobile background service), OS battery managers, screen locking, tab closure, or backgrounding may pause `watchPosition`. Volunteers are instructed: *"Keep ReliefLink open and location services enabled during your delivery."* Pending network updates stay in bounded in-memory queues (max `25` items, never persisted to browser storage).

</details>

[↑ Back to top](#relieflink)

---

## 🔒 10. Security, Privacy & SDG Alignment

- **Security:** Stateless HMAC-SHA256 JWT authentication, BCrypt password and ack-code hashing, role & area guards (`SecurityConfig`, `@PreAuthorize`, `CoordinatorAreaSupport`), ownership isolation, `Cache-Control: no-store` + `X-Content-Type-Options: nosniff` on certificate/evidence/export downloads, MIME + extension + magic-byte + UUID + path-traversal validation on file uploads, and OWASP CSV formula-injection neutralization (`CsvSupport`).
- **Privacy:** Exact residential addresses, national ID numbers, `passwordHash`, `certificateStoragePath`, `acknowledgementCodeHash`, and plaintext codes are excluded from normal APIs, notifications, exports, and audit logs.
- **SDG Alignment:** Reports align platform coordination metrics across SDGs 1, 2 (`FOOD`), 3 (`HYGIENE`/`MEDICAL_SUPPLIES`), 6 (`WATER`), 12 (offer utilization), and 17 (partner/volunteer participation), explicitly labeled as platform coordination metrics rather than official UN measurements.

[↑ Back to top](#relieflink)

---

## ✅ 11. Verified Test Results & Current Status

- **Backend (`.\mvnw.cmd clean package` against MySQL `relieflink_test`):** **63 passed, 0 failed, 0 errors, 0 skipped** across **15** Java test suites (including `RealTimeTrackingIntegrationTest` covering acceptance auto-start, Haversine distance, idempotency, out-of-order handling, pickup continuation, delivery stop, reassignment isolation, REST & WebSocket `TrackingChannelInterceptor` authorization, and `PartnerOrganizationIntegrationTest` NGO certificate verification), building `target/relieflink-0.0.1-SNAPSHOT.jar`.
- **Frontend (`npx vitest run --pool=vmThreads --maxWorkers=1` + `npm run build`):** **13 test files passed, 59 tests passed** (Vitest/JSDOM with mocked APIs & geolocation, including `TrackingModule.test.jsx`), and `vite v6.4.6` built `dist/` (`702` modules). *(Note: no standalone ESLint `lint` script is configured in `frontend/package.json`.)*
- **Known Limitations & Environment Notes:**
  - Automated live Chrome DevTools geolocation testing was not executed in an interactive browser window; backend REST/WebSocket/MySQL tracking and frontend React/Vitest geolocation tests are verified via automated suites, while physical mobile device GPS testing requires an HTTPS LAN origin (`VITE_API_BASE_URL` / `VITE_WS_BASE_URL`).
  - Notifications use persistent MySQL storage with 30-second frontend polling (delivery tracking updates stream live over `/ws/tracking` STOMP WebSockets).
  - Full architecture & demo walkthrough details are maintained in [docs/ARCHITECTURE_API_AND_DEMO.md](docs/ARCHITECTURE_API_AND_DEMO.md).

[↑ Back to top](#relieflink)
