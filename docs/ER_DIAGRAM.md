# ReliefLink – Entity-Relationship Diagram (Partner Organization Module)

```mermaid
erDiagram
    PARTNER_ORGANIZATIONS ||--|| USERS : "linked account (partner_id)"
    PARTNER_ORGANIZATIONS ||--o{ PARTNER_VERIFICATION_HISTORY : "has review history"
    PARTNER_ORGANIZATIONS ||--o{ RESOURCE_OFFERS : "publishes"
    USERS ||--o{ AUDIT_EVENTS : "triggers (actor_id)"

    PARTNER_ORGANIZATIONS {
        BIGINT id PK
        VARCHAR name
        VARCHAR type
        VARCHAR contact_person
        VARCHAR phone
        VARCHAR service_area
        VARCHAR email UK
        VARCHAR registration_number
        VARCHAR description
        VARCHAR website
        VARCHAR verification_document_ref
        VARCHAR verification_status
        VARCHAR rejection_reason
        VARCHAR reviewed_by
        DATETIME reviewed_at
        DATETIME created_at
        DATETIME updated_at
    }

    USERS {
        BIGINT id PK
        VARCHAR name
        VARCHAR email UK
        VARCHAR password_hash
        VARCHAR role
        BIT enabled
        BIGINT partner_id UK
        DATETIME created_at
        DATETIME updated_at
    }

    PARTNER_VERIFICATION_HISTORY {
        BIGINT id PK
        BIGINT partner_id FK
        VARCHAR previous_status
        VARCHAR new_status
        VARCHAR reason
        VARCHAR reviewed_by
        DATETIME reviewed_at
    }

    RESOURCE_OFFERS {
        BIGINT id PK
        BIGINT partner_id FK
        VARCHAR category
        VARCHAR title
        VARCHAR description
        DECIMAL quantity
        DECIMAL available_quantity
        VARCHAR unit
        VARCHAR area
        DATETIME available_from
        DATETIME available_until
        VARCHAR status
        BIGINT version
        DATETIME created_at
        DATETIME updated_at
    }

    AUDIT_EVENTS {
        BIGINT id PK
        BIGINT actor_id
        VARCHAR actor_email
        VARCHAR entity_type
        BIGINT entity_id
        VARCHAR action
        VARCHAR description
        DATETIME created_at
    }
```
