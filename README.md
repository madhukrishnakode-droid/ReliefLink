# ReliefLink

ReliefLink is a full-stack Disaster Resource Coordination platform that connects partner organizations, field coordinators, and volunteers to coordinate verified community needs, resource offers, allocations, and field deliveries.

> **Disclaimer:** ReliefLink is intended for non-emergency humanitarian resource coordination and is not a replacement for official emergency services.

## Current Implementation Status

- **Module 1 – Project Foundation:** Completed
  - Spring Boot layered package structure (`com.relieflink`)
  - Core JPA domain entities, enums, relationships, and Spring Data JPA repositories
  - MySQL configuration via environment variables (with local `dev` profile)
  - Global JSON exception handling (`GlobalExceptionHandler`)
  - Base JWT + Spring Security skeleton (`SecurityConfig`, `JwtService`, `JwtAuthenticationFilter`, `CustomUserDetailsService`)
  - Basic health endpoint (`GET /api/health`)
  - React + Vite frontend foundation (`frontend/`) with React Router, Axios, Bootstrap, and Recharts

Upcoming modules (not yet implemented): Authentication & Authorization (Module 2), Partner Organization Management (Module 3), Community Needs Management (Module 4), Resource Offer Management (Module 5), Resource Matching & Allocation (Module 6), Dispatch & Volunteer Management (Module 7), Delivery & Verified Fulfilment (Module 8), Role-Based Dashboards (Module 9), Reports & Analytics (Module 10), Notifications & Audit History (Module 11), and Final Integration & Testing (Module 12).

## Technology Stack & Versions

### Backend
- **Java:** 27 (`27.0.1.1` runtime; `<java.version>17</java.version>` compiler release)
- **Spring Boot:** `4.2.0` (`spring-boot-starter-webmvc`, `spring-boot-starter-data-jpa`, `spring-boot-starter-security`, `spring-boot-starter-validation`, `spring-boot-devtools`)
- **JWT:** `io.jsonwebtoken:jjwt-*` `0.12.6`
- **Utilities:** Lombok
- **Database Driver:** MySQL Connector/J
- **Build Tool:** Maven Wrapper (`mvnw` / `mvnw.cmd`)

### Frontend
- **React:** `19.x` (`^19.0.0`)
- **Vite:** `6.x` (`^6.2.0`)
- **React Router:** `react-router-dom` (`^7.4.0`)
- **HTTP Client:** Axios (`^1.8.4`)
- **UI & Charts:** Bootstrap (`^5.3.3`), Recharts (`^2.15.1`)

### Database
- **MySQL:** `8.0` (`relieflink` schema)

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
├── .mvn/wrapper/
│   └── maven-wrapper.properties
├── src/
│   ├── main/
│   │   ├── java/com/relieflink/
│   │   │   ├── ReliefLinkApplication.java
│   │   │   ├── config/
│   │   │   │   └── AppConfig.java
│   │   │   ├── controllers/
│   │   │   │   └── HealthController.java
│   │   │   ├── dto/
│   │   │   │   ├── ApiErrorResponse.java
│   │   │   │   └── HealthResponse.java
│   │   │   ├── exceptions/
│   │   │   │   ├── BadRequestException.java
│   │   │   │   ├── ConflictException.java
│   │   │   │   ├── GlobalExceptionHandler.java
│   │   │   │   ├── ResourceNotFoundException.java
│   │   │   │   └── UnprocessableEntityException.java
│   │   │   ├── models/
│   │   │   │   ├── AidNeed.java
│   │   │   │   ├── Allocation.java
│   │   │   │   ├── AllocationStatus.java
│   │   │   │   ├── AuditEvent.java
│   │   │   │   ├── DeliveryProof.java
│   │   │   │   ├── DispatchStatus.java
│   │   │   │   ├── DispatchTask.java
│   │   │   │   ├── NeedStatus.java
│   │   │   │   ├── OfferStatus.java
│   │   │   │   ├── PartnerOrganization.java
│   │   │   │   ├── ResourceOffer.java
│   │   │   │   ├── Role.java
│   │   │   │   ├── UrgencyLevel.java
│   │   │   │   ├── User.java
│   │   │   │   └── VerificationStatus.java
│   │   │   ├── repos/
│   │   │   │   ├── AidNeedRepo.java
│   │   │   │   ├── AllocationRepo.java
│   │   │   │   ├── AuditEventRepo.java
│   │   │   │   ├── DeliveryProofRepo.java
│   │   │   │   ├── DispatchTaskRepo.java
│   │   │   │   ├── PartnerRepo.java
│   │   │   │   ├── ResourceOfferRepo.java
│   │   │   │   └── UserRepo.java
│   │   │   ├── security/
│   │   │   │   ├── CustomUserDetailsService.java
│   │   │   │   ├── JwtAuthenticationFilter.java
│   │   │   │   ├── JwtService.java
│   │   │   │   └── SecurityConfig.java
│   │   │   └── services/
│   │   │       ├── HealthService.java
│   │   │       └── HealthServiceImpl.java
│   │   └── resources/
│   │       ├── application.properties
│   │       ├── application-dev.properties
│   │       ├── static/
│   │       └── templates/
│   └── test/
│       └── java/com/relieflink/
│           └── ReliefLinkApplicationTests.java
└── frontend/
    ├── .env.example
    ├── index.html
    ├── package.json
    ├── vite.config.js
    └── src/
        ├── api/
        │   ├── axiosClient.js
        │   └── healthApi.js
        ├── assets/
        ├── components/
        │   └── Navbar.jsx
        ├── context/
        ├── hooks/
        ├── layouts/
        │   └── MainLayout.jsx
        ├── pages/
        │   └── HomePage.jsx
        ├── routes/
        │   └── AppRoutes.jsx
        ├── styles/
        │   └── app.css
        ├── utils/
        │   └── constants.js
        ├── App.jsx
        └── main.jsx
```

## MySQL Configuration

Ensure the `relieflink` schema exists in MySQL:

```sql
CREATE DATABASE IF NOT EXISTS relieflink;
```

Base configuration ([application.properties](src/main/resources/application.properties)) reads database and JWT settings from environment variables, while [application-dev.properties](src/main/resources/application-dev.properties) enables `spring.jpa.hibernate.ddl-auto=update` and SQL logging for local development.

## Required Environment Variables

Use [.env.example](.env.example) as a template (never commit actual credentials or secrets):

| Variable | Description | Example |
|---|---|---|
| `DB_URL` | JDBC URL for MySQL `relieflink` database | `jdbc:mysql://localhost:3306/relieflink?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC` |
| `DB_USERNAME` | MySQL username | `your_mysql_username` |
| `DB_PASSWORD` | MySQL password | `your_mysql_password` |
| `JWT_SECRET` | Secret key (>= 32 bytes) for JWT HMAC signing | `replace-with-a-strong-256-bit-secret-key-for-local-dev-only` |
| `JWT_EXPIRATION_MS` | Token lifetime in milliseconds | `86400000` |
| `SPRING_PROFILES_ACTIVE` | Active Spring profile (`dev` enables Hibernate `ddl-auto=update`) | `dev` |
| `CORS_ALLOWED_ORIGINS` | Comma-separated allowed frontend origins | `http://localhost:5173` |

Frontend ([frontend/.env.example](frontend/.env.example)):

| Variable | Description | Example |
|---|---|---|
| `VITE_API_BASE_URL` | Backend API base URL | `http://localhost:8080` |

## Setup & Startup Commands

### Backend

From `ReliefLink_Project`:

```powershell
# Compile and run backend tests (with DB_USERNAME, DB_PASSWORD, JWT_SECRET set)
.\mvnw.cmd clean test

# Start the Spring Boot backend
.\mvnw.cmd spring-boot:run
```

Verify backend availability:

```text
GET http://localhost:8080/api/health
```

### Frontend

From `ReliefLink_Project/frontend`:

```powershell
# Install dependencies
npm install

# Start Vite development server (http://localhost:5173)
npm run dev

# Create production build
npm run build
```
