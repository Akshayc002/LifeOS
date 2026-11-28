# LifeOS Architecture

LifeOS is structured as a **modular monolith** backend with a separate responsive SPA/PWA frontend. See [PRODUCT_SPEC.md](./PRODUCT_SPEC.md) for full product requirements.

## High-Level Components

```text
[ React + TypeScript + Vite PWA ]
        │  REST /api/v1/** (Same-origin cookie + CSRF)
        ▼
[ Spring Boot 3.x Modular Monolith ]
  ├── identity      (User, UserPreference, Session auth)
  ├── capture       (InboxItem, Tags, Attachments)
  ├── projects      (Idea, Project, Milestone, Task, Notes)
  ├── knowledge     (Phase 2: Links, Docs, Extraction, Collections)
  ├── finance       (Phase 3: Accounts, Txns, CSV Import, Budgets)
  ├── learning      (Later: Roadmaps, Topics, Resources)
  ├── personal      (Reminders, Lists, Habits)
  ├── integrations  (Phase 4: Google Drive/Cal/Gmail, GitHub)
  ├── assistant     (Phase 5: Grounded chat, Approval-based actions)
  ├── files         (StorageService abstraction, StoredFile)
  ├── audit         (AuditEvent append-only trail)
  └── shared        (Security, OpenAPI, Exception handling, Search)
        │                          │
        ▼                          ▼
[ PostgreSQL 16 ]       [ S3 / MinIO Object Storage ]
(Authoritative DB)       (Uploaded files & exports)
```

## Module Rules

1. Modules are separated by package boundary under `com.lifeos.<module>`.
2. Modules interact only through public service/API classes or Spring application events, not by querying another module's JPA repositories directly.
3. Controllers accept and return DTOs; JPA entities are never exposed directly in HTTP responses.
4. Every protected query and mutation enforces `owner_user_id` ownership on the backend.
5. All schema changes are managed exclusively through versioned Flyway SQL migrations under `backend/src/main/resources/db/migration`.

## Architecture Decision Records

- [ADR-0001: Modular Monolith & Session Cookie Authentication](./docs/adr/0001-modular-monolith-and-session-auth.md)
