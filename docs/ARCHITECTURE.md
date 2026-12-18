# ReliefLink – System Architecture

```mermaid
flowchart TD
    UI["React + Vite Frontend (frontend/)"] -->|REST + Bearer JWT| SEC["Spring Security + JwtAuthenticationFilter"]
    SEC -->|Role Checks: PARTNER / REVIEWER / COORDINATOR| CTRL["REST Controllers\n(Auth, Partner, Dashboard, Offer, CoordinatorCatalogue)"]
    CTRL -->|Validates DTOs & Resolves Principal| SVC["Service Layer\n(@Transactional, AuditService, OfferAllocationContract)"]
    SVC -->|Scheduled Expiration| SCHED["OfferExpirationScheduler (@Scheduled)"]
    SVC -->|Specifications, JPQL, PESSIMISTIC_WRITE| REPO["Spring Data JPA Repositories"]
    REPO --> DB[("MySQL 8: relieflink\nManaged via Flyway V1/V2")]
```

## Layer Responsibilities
- **Security Layer**: Stateless Bearer JWT (`JwtService`, `JwtAuthenticationFilter`), BCrypt password hashing, method-level `@PreAuthorize`, CORS, and JSON 401/403 error responses.
- **Controller Layer**: Request DTO validation (`@Valid`), user identity extraction via `PartnerIdentityResolver`, HTTP status mapping, OpenAPI annotations.
- **Service Layer**: Verification workflow state machine, re-verification policy, pessimistic write locking (`findForUpdate`, `findByIdForAllocation`) for concurrency safety, `AuditService` event recording.
- **Data Layer**: MySQL schema managed via Flyway (`V1__baseline_schema.sql`, `V2__partner_enhancements_audit_history.sql`) with `CHECK` constraints and indexes.
