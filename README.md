# ReliefLink

ReliefLink is a full-stack Disaster Resource Coordination platform that connects partner organizations, field coordinators, and volunteers to coordinate verified community needs, resource offers, allocations, and field deliveries.

> **Disclaimer:** ReliefLink is intended for non-emergency humanitarian resource coordination and is not a replacement for official emergency services.

## Current Implementation Status

- **Module 1 – Project Foundation:** Completed
  - Spring Boot layered package structure (`com.relieflink`), 8 core JPA entities, 8 repositories, MySQL environment configuration, `GlobalExceptionHandler`, `GET /api/health`, and React + Vite foundation.
- **Module 2 – Authentication and Authorization:** Completed
  - User registration (`POST /api/auth/register` for `PARTNER` and `VOLUNTEER`, rejecting public `COORDINATOR` registration)
  - User login (`POST /api/auth/login` returning signed JWT + user info)
  - Authenticated user profile (`GET /api/auth/me`)
  - Role-based endpoint & `@PreAuthorize` authorization (`ROLE_COORDINATOR`, `ROLE_PARTNER`, `ROLE_VOLUNTEER`)
  - Development-only coordinator provisioning (`DataInitializer` active on `dev` profile)
  - React `AuthContext`, centralized Axios instance (`axiosInstance.js`), `ProtectedRoute`, `RoleBasedRoute`, `/login`, `/register`, `/unauthorized`, and minimal role landing views

Upcoming modules (not yet implemented): Partner Organization Management (Module 3), Community Needs Management (Module 4), Resource Offer Management (Module 5), Resource Matching & Allocation (Module 6), Dispatch & Volunteer Management (Module 7), Delivery & Verified Fulfilment (Module 8), Role-Based Dashboards (Module 9), Reports & Analytics (Module 10), Notifications & Audit History (Module 11), and Final Integration & Testing (Module 12).

## Technology Stack & Versions

### Backend
- **Java:** 27 (`27.0.1.1` runtime; `<java.version>17</java.version>` compiler release)
- **Spring Boot:** `4.2.0` (`spring-boot-starter-webmvc`, `spring-boot-starter-data-jpa`, `spring-boot-starter-security`, `spring-boot-starter-validation`, `spring-boot-devtools`)
- **JWT:** `io.jsonwebtoken:jjwt-*` `0.12.6`
- **Utilities:** Lombok, BCryptPasswordEncoder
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

## User Roles

1. `COORDINATOR` – Field Coordinator (provisioned securely; public registration rejected with HTTP `403`)
2. `PARTNER` – Partner Organization representative (can register publicly and log in prior to Module 3 organization verification)
3. `VOLUNTEER` – Field Volunteer (can register publicly)

## Authentication & Authorization API

### Public Endpoints
- `GET /api/health` – Application availability check
- `POST /api/auth/register` – Register `PARTNER` or `VOLUNTEER` account
  - Body: `{ "name": "...", "email": "...", "password": "min 8 chars (<= 72 bytes)", "role": "PARTNER" | "VOLUNTEER" }`
  - Responses: `201 Created` (`UserProfileDTO`), `400 Bad Request` (validation / invalid role), `403 Forbidden` (`COORDINATOR` registration attempt), `409 Conflict` (duplicate email)
- `POST /api/auth/login` – Authenticate credentials and issue JWT
  - Body: `{ "email": "...", "password": "..." }`
  - Responses: `200 OK` (`AuthResponse`: `token`, `tokenType`, `expiresIn`, `userId`, `name`, `email`, `role`), `401 Unauthorized` (generic invalid credentials message)

### Protected Endpoints (`Authorization: Bearer <JWT>`)
- `GET /api/auth/me` – Returns current authenticated `UserProfileDTO` (`id`, `name`, `email`, `role`, `createdAt`) from security context
- `GET /api/coordinator/access`, `/api/coordinator/**`, `/api/reports/**` – `ROLE_COORDINATOR` only
- `GET /api/partner/access`, `/api/partner/**` – `ROLE_PARTNER` only
- `GET /api/volunteer/access`, `/api/volunteer/**` – `ROLE_VOLUNTEER` only
- `GET /api/notifications` – Any authenticated user

## JWT & Logout Security Notes

- JWTs are signed with HMAC-SHA using `JWT_SECRET` (minimum 32 bytes) and expire based on `JWT_EXPIRATION_MS` (default `86400000` ms / 24 hours).
- `JwtAuthenticationFilter` validates Bearer tokens and loads authorities from `CustomUserDetailsService` on each request using stateless sessions (`SessionCreationPolicy.STATELESS`).
- **Client-side logout:** Removing `relieflink_token` from `localStorage` clears frontend session state and blocks protected React routes, but does **not** revoke an already-issued JWT on the server before expiration.
- **Token storage & transport:** `localStorage` is used for JWT persistence for Module 1/2 compatibility; because `localStorage` is accessible to JavaScript (XSS risk), production deployments must serve over **HTTPS** with strict CSP/XSS protections.

## Frontend Authentication Routes

- `/login` – Email/password sign-in with show/hide password, validation, and role-based redirect
- `/register` – Account registration (`PARTNER` or `VOLUNTEER` only) with confirm password validation and redirect to `/login`
- `/unauthorized` – HTTP 403 access-denied view
- `/coordinator/dashboard` – Protected `COORDINATOR` landing route
- `/partner/dashboard` – Protected `PARTNER` landing route
- `/volunteer/dashboard` – Protected `VOLUNTEER` landing route

## Project Folder Structure

```text
ReliefLink_Project/
├── .env.example
├── .gitattributes
├── .gitignore
├── mvnw
├── mvnw.cmd
├── pom.xml
├── README.md
├── src/
│   ├── main/
│   │   ├── java/com/relieflink/
│   │   │   ├── ReliefLinkApplication.java
│   │   │   ├── config/ (AppConfig, DataInitializer)
│   │   │   ├── controllers/ (HealthController, AuthController, RoleAccessController)
│   │   │   ├── dto/ (ApiErrorResponse, HealthResponse, RegisterRequest, LoginRequest, AuthResponse, UserProfileDTO)
│   │   │   ├── exceptions/ (GlobalExceptionHandler + custom exceptions)
│   │   │   ├── models/ (User, PartnerOrganization, AidNeed, ResourceOffer, Allocation, DispatchTask, DeliveryProof, AuditEvent + enums)
│   │   │   ├── repos/ (8 JpaRepository interfaces)
│   │   │   ├── security/ (SecurityConfig, JwtService, JwtAuthenticationFilter, CustomUserDetailsService)
│   │   │   └── services/ (HealthService, HealthServiceImpl, AuthService, AuthServiceImpl)
│   │   └── resources/ (application.properties, application-dev.properties)
│   └── test/
│       ├── java/com/relieflink/ (ReliefLinkApplicationTests, AuthControllerIntegrationTest, DataInitializerTest)
│       └── resources/ (application-test.properties)
└── frontend/
    ├── .env.example
    ├── index.html
    ├── package.json
    ├── vite.config.js
    └── src/
        ├── api/ (axiosInstance.js, axiosClient.js, authApi.js, healthApi.js)
        ├── components/ (Navbar.jsx)
        ├── context/ (AuthContext.jsx)
        ├── hooks/ (useAuth.js)
        ├── layouts/ (MainLayout.jsx)
        ├── pages/ (HomePage.jsx, auth/Login.jsx, auth/Register.jsx, auth/Unauthorized.jsx, dashboards/RoleDashboardPlaceholder.jsx)
        ├── routes/ (AppRoutes.jsx, ProtectedRoute.jsx, RoleBasedRoute.jsx)
        ├── styles/ (app.css)
        ├── test/ (setup.js, AuthModule.test.jsx)
        └── utils/ (constants.js)
```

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

## Coordinator Account Provisioning

- **Development (`dev` profile):** [DataInitializer.java](src/main/java/com/relieflink/config/DataInitializer.java) reads `COORDINATOR_NAME`, `COORDINATOR_EMAIL`, and `COORDINATOR_PASSWORD` on startup, hashes the password with BCrypt, and inserts the account only if `COORDINATOR_EMAIL` does not already exist. Passwords are never logged.
- **Production:** Run with a non-`dev` profile (`DataInitializer` is disabled) and provision coordinator accounts securely via controlled database migration or an encrypted administrative onboarding process with rotated credentials.

## Setup, Startup & Test Commands

### Backend

From `ReliefLink_Project`:

```powershell
# Run backend tests against isolated relieflink_test schema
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
