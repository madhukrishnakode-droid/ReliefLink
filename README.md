# ReliefLink – Disaster Resource Coordination Platform (Partner Organization Module)

ReliefLink is a non-emergency humanitarian coordination platform connecting **Partner Organizations**, **Field Coordinators**, and **Volunteers** (aligned with **SDG 11**, **SDG 13**, and **SDG 17**).

> **Non-Emergency Notice:** ReliefLink is intended strictly for non-emergency humanitarian resource planning and aid coordination. Immediate life-threatening emergencies must be directed to official emergency services.

## Tech Stack
- **Backend**: Java 17, Spring Boot 3.4.1, Spring Web, Spring Data JPA, Hibernate, Spring Security (Stateless JWT + BCrypt), Jakarta Bean Validation, Flyway, Springdoc OpenAPI/Swagger, JUnit 5 & Mockito.
- **Database**: MySQL (`relieflink` schema).
- **Frontend**: React 18, Vite, React Router DOM, Axios, Recharts, Lucide Icons (`frontend/`).

## Prerequisites
- Java 17+
- MySQL 8.x running on `localhost:3306` with database `relieflink` (`CREATE DATABASE IF NOT EXISTS relieflink;`)
- Node.js 18+ and npm (for the React frontend)

## Backend Setup & Run
1. Review `.env.example` and export environment variables in your shell (never commit real secrets):
   ```powershell
   $env:DB_URL="jdbc:mysql://localhost:3306/relieflink"
   $env:DB_USERNAME="root"
   $env:DB_PASSWORD="<your-mysql-password>"
   $env:JWT_SECRET="<32+-char-random-secret>"
   $env:REVIEWER_EMAIL="reviewer@relieflink.org"
   $env:REVIEWER_PASSWORD="<reviewer-password>"
   ```
2. Start the Spring Boot backend:
   ```powershell
   .\mvnw.cmd spring-boot:run
   ```
3. Access Swagger UI:
   - `http://localhost:8080/swagger-ui.html`
   - OpenAPI spec: `http://localhost:8080/v3/api-docs`

## Running Backend Tests
Tests run against an isolated H2 in-memory database (`test` profile) without touching your MySQL `relieflink` database:
```powershell
.\mvnw.cmd test
```

## Frontend Setup & Run
```powershell
cd frontend
copy .env.example .env
npm install
npm run dev
```
The frontend runs at `http://localhost:5173`.

To build for production:
```powershell
npm run build
```

## Postman Collection
Import both files from `postman/`:
- `postman/ReliefLink-Partner-Module.postman_collection.json`
- `postman/ReliefLink-Local.postman_environment.json`

## Documentation
- [Architecture Diagram](docs/ARCHITECTURE.md)
- [Entity-Relationship Diagram](docs/ER_DIAGRAM.md)
- [Team Integration Guide](docs/INTEGRATION_GUIDE.md)
