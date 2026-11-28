# LifeOS Build Status

**Current Phase:** Phase 6 Complete — All Planned Phases (0–6) Delivered  
**Current Milestone:** Phase 6 (Refinement) Complete!

## Confirmed Product & Technical Decisions

- **Auth (Phase 0):** Single-user personal account via one-time owner bootstrap, Argon2id password hashing, `HttpOnly; SameSite=Lax` session cookies, SPA `XSRF-TOKEN` / `X-XSRF-TOKEN` CSRF protection, and login rate limiting.
- **Defaults:** Currency `INR` (configurable in Settings), Timezone `Asia/Kolkata`.
- **Architecture:** Modular monolith (`backend/` Java 21 + Spring Boot 3.4 + `spring-boot-devtools`) + separate SPA/PWA (`frontend/` React 18 + Vite + TS + Tailwind).
- **Data & Storage:** PostgreSQL 16 authoritative structured DB; S3-compatible object storage (`cgr.dev/chainguard/minio` locally) behind `StorageService` with automatic bucket initialization; Google Drive strictly opt-in for later selected import/backup.

## Completed

- **Phase 0 (M0.1 & M0.2):** Foundation skeleton, Docker Compose (`postgres:16-alpine` + `cgr.dev/chainguard/minio`), CI, Flyway `V1__init_core.sql`, auth/session/CSRF/rate-limiting, preferences, audit trail, storage abstraction, and responsive App Shell + Settings UI.
- **Phase 1 — M1.1 (Universal Capture Inbox & Tags):** Migration `V2__capture_and_tags.sql`, `capture` API, URL normalization & duplicate warnings, Quick Capture modal, Capture Inbox page, and Command Center triage summary.
- **Phase 1 — M1.2 (Ideas & Triage):** Migration `V3__ideas_and_projects_base.sql`, Idea CRUD, triage workflow, Inbox → Idea conversion, Accepted Idea → Project conversion, and Ideas Backlog UI.
- **Phase 1 — M1.3 (Projects, Milestones & Tasks):**
  - Migration `V4__milestones_tasks_notes.sql` (`milestones`, `tasks`, `project_notes`).
  - `projects` module: Full Project CRUD, archive & delete (`PROJECT_DELETED` audit), Milestones CRUD, Tasks CRUD (`INBOX → TODO → IN_PROGRESS → BLOCKED → DONE`) with automatic `completedAt`, Inbox → Task conversion (`INBOX_CONVERTED_TO_TASK`), Project Notes CRUD, Activity timeline, and deterministic `ProjectHealthCalculator` (`HEALTHY`, `AT_RISK`, `NEEDS_ATTENTION`, `INACTIVE` with human-readable explanation).
  - Frontend: Project Studio (`Projects`, `Ideas Backlog`, `All Tasks`), `ProjectDetailPage` (`/projects/:projectId`) with Overview editing, Health card, List & Kanban task views (drag-and-drop + select transitions), Milestones, Notes, Activity timeline, `"To Task"` on Capture Inbox, and `Active Projects` on Command Center.
  - Verified: Backend `mvn -B test` (`17/17` passed), Frontend `pnpm typecheck`, `pnpm test` (`6/6` passed), `pnpm build`, and live browser QA at `http://localhost:5173/`.

- **Phase 1 — M1.4 (Basic Reminders & Expanded Command Center):**
  - Migration `V5__reminders.sql` (`reminders` table and `idx_reminders_owner_status_remind` index).
  - `personal` & `shared` backend: Reminder CRUD (`/api/v1/reminders`) with timezone-aware (`IdentityService`) next-occurrence scheduling (`DAILY`, `WEEKLY`, `MONTHLY`) on completion and `REMINDER_DELETED` audit logging, plus `GET /api/v1/command-center` aggregating timezone, open/overdue/due-today tasks, overdue/upcoming reminders, active projects, recent ideas, and inbox triage summary.
  - Frontend: Personal Reminders page (`/personal`) with create form, status tabs (`PENDING`, `DONE`, `DISMISSED`, `ALL`), overdue badges, 1-click Done/Dismiss, recurring next-occurrence feedback, and inline Delete confirmation; Expanded Command Center (`/`) with 4 KPI cards and 4 widgets (`Today & Overdue Tasks` with 1-click `Done`, `Due & Upcoming Reminders` with 1-click `Done`/`Dismiss`, `Active Projects`, `Inbox & Ideas Triage`); Task delete support in Project Studio `All Tasks` tab.
  - Verified: Backend `mvn -B test` (`18/18` passed), Frontend `pnpm typecheck`, `pnpm test` (`5` files, `7` tests passed), `pnpm build`, and live browser QA at `http://localhost:5173/`.

- **Phase 1 — M1.5 (Global FTS Search, PWA & Core Export):**
  - Migration `V6__search_indexes.sql` adding PostgreSQL GIN full-text search indexes across `inbox_items`, `ideas`, `projects`, `tasks`, `project_notes`, and `reminders`.
  - `search` & `export` backend: `GET /api/v1/search` using PostgreSQL `to_tsvector`/`websearch_to_tsquery` + `ts_rank` ranking with safe escaped `LIKE` fallback and deep routes; `GET /api/v1/export/core.json`, `GET /api/v1/export/tasks.csv`, and `GET /api/v1/export/core.zip` (JSON + CSVs + README) with `DATA_EXPORTED` audit logging.
  - Frontend & PWA: `SearchModal` (`Ctrl+K` / `Cmd+K` global shortcut, type filter chips, arrow/Enter keyboard navigation, `?tab=` sync in `ProjectsStudioPage`), `SettingsPage` Data Export & Portability card + PWA shell status badge, `manifest.webmanifest` icons (`icon.svg`, `icon-192.png`, `icon-512.png`), and `/sw.js` static-shell Service Worker registered in `main.tsx` (explicitly bypassing `/api/` and `/actuator/`).
  - Verified: Backend `mvn -B test` (`19/19` passed), Frontend `pnpm typecheck`, `pnpm test` (`7` files, `9` tests passed), `pnpm build`, and live browser QA at `http://localhost:5173/`.

- **Phase 2 (Knowledge Hub / Research Vault):**
  - Migration `V7__knowledge_hub.sql` (`knowledge_collections`, `knowledge_items`, `knowledge_links`, and `idx_knowledge_items_fts` GIN index).
  - `knowledge` backend (`KnowledgeController`, `KnowledgeService`, `TextExtractionService` with Apache PDFBox 3.0.4, DOCX XML extraction, plain-text/Markdown/code/CSV/JSON extraction, explicit `NOT_APPLICABLE` / `EXTRACTED` / `PARTIAL` / `FAILED` / `UNSUPPORTED` statuses, S3/MinIO upload & download via `StorageService` + `stored_files`, Inbox → Knowledge conversion, bidirectional Links & Backlinks).
  - Integrated `KNOWLEDGE_ITEM` into `GlobalSearchService` (`Ctrl+K`), `CoreExportService` (`core.json` + `knowledge_items.csv` in `core.zip`), and `CommandCenterService` (`recentKnowledge`).
  - Frontend: `KnowledgeHubPage` (`/knowledge`), `KnowledgeDetailPage` (`/knowledge/:itemId`), `"To Knowledge"` button on `CaptureInboxPage`, `Recent Research` widget on `HomePage`, and `Knowledge` filter in `SearchModal`.
  - Verified: Backend `mvn -B test` (`22/22` passed), Frontend `pnpm typecheck`, `pnpm test` (`8` files, `10` tests passed), `pnpm build`, and live browser QA at `http://localhost:5173/`.

- **Phase 3 (Finance Center):**
  - Migration `V8__finance_center.sql` (`fin_accounts`, `fin_categories`, `fin_transactions` with `idx_fin_transactions_fts` GIN index, `fin_transaction_splits`, `fin_budgets`, `fin_recurring_rules`, `fin_liabilities`, `fin_investments`).
  - `finance` backend (`FinanceController`, `FinanceService`, `CsvStatementParser`): `BigDecimal` (`NUMERIC(18,2)`) decimal-accurate ledger, automatic default category seeding, transfers strictly excluded from income/expense totals, split transaction validation, CSV statement import preview with SHA-256 + date/amount/direction duplicate detection before commit, monthly budgets & variance, recurring rules execution, liabilities/EMIs, investments (`FD`/`RD`/`SIP`/`MUTUAL_FUND`/`STOCK` with explicit `valueAsOfDate` & `valueSource`), 6-month cash-flow reports, and CSV export (`FINANCE_CSV_EXPORTED` audit).
  - Integrated `FINANCE_TRANSACTION` into `GlobalSearchService` (`Ctrl+K`) and `financeSummary` into `CommandCenterService`.
  - Frontend: `FinancePage` (`/finance`) with 5 tabs (`Overview & Reports`, `Transactions`, `CSV Import`, `Accounts & Categories`, `Budgets, EMIs & Investments`), Command Center `Finance` summary card, and `Finance` filter in `SearchModal`.
  - Verified: Backend `mvn -B test` (`23/23` passed), Frontend `pnpm typecheck`, `pnpm test` (`9` files, `11` tests passed), `pnpm build`, and live browser QA at `http://localhost:5173/`.

- **Phase 4 (Integrations):**
  - Migration `V9__integrations.sql` (`integration_connections`, `integration_action_proposals`, `integration_sync_items`).
  - `integrations` backend (`IntegrationProperties`, `TokenEncryptionService` using AES-256-GCM with random 96-bit IV, `GoogleIntegrationClient` for OAuth 2.0 + Calendar + Gmail + Drive, `GitHubIntegrationClient` for PAT verification + Repos/Issues/PRs sync + Issue creation, `IntegrationService`, `IntegrationController`): encrypted token storage, minimum scopes, disconnect/revoke, rate-limit/revocation/partial-failure handling, and approval-gated external write proposals (`CREATE_CALENDAR_EVENT`, `CREATE_GMAIL_DRAFT`, `BACKUP_TO_DRIVE`, `CREATE_GITHUB_ISSUE`).
  - Frontend: `IntegrationsPage` (`/integrations`) showing connection statuses, granted scopes, transparent `.env` OAuth configuration notice, GitHub PAT connection form, Approval-Gated External Actions queue, and Synced External Items tabs (`All`, `Calendar`, `Gmail`, `Drive`, `GitHub`).
  - Verified: Backend `mvn -B test` (`25/25` passed), Frontend `pnpm typecheck`, `pnpm test` (`10` files, `12` tests passed), `pnpm build`, and live browser QA at `http://localhost:5173/integrations`.

- **Phase 5 (Personal Assistant & Voice):**
  - Migration `V10__assistant.sql` (`assistant_threads`, `assistant_messages`, `assistant_proposals`).
  - `assistant` backend (`AssistantService`, `AssistantController`): local grounded Q&A over `CommandCenterService`, `GlobalSearchService`, and `IntegrationService` with source citations (`entityType`, `id`, `title`, `snippet`, `route`), stale/disconnected integration notices, and strict approval-gated write proposals (`CREATE_TASK`, `CREATE_REMINDER`, `CREATE_INBOX_ITEM`, `CREATE_KNOWLEDGE_NOTE`) logged to `audit_events`.
  - Frontend: `AssistantPage` (`/assistant`) with session threads, quick prompt chips, clickable source citations, inline `Approve & Execute` / `Reject` proposal cards, and browser Web Speech API (`SpeechRecognition`) voice input.
  - Verified: Backend `mvn -B test` (`26/26` passed), Frontend `pnpm typecheck`, `pnpm test` (`11` files, `13` tests passed), `pnpm build`, and live browser QA at `http://localhost:5173/assistant`.
- **Phase 5.1 — AI + Voice Assistant Upgrade:** Completed multi-provider AI (`LOCAL_GROUNDED`, `GEMINI`, `OPENAI_COMPATIBLE`, `OLLAMA`) with AES-256-GCM encrypted API key storage (`V11__assistant_ai_config.sql`, `/api/v1/assistant/settings`), low-risk auto-execution (`AUTO_EXECUTED` for tasks, reminders, inbox items, notes, ideas), explicit confirmation gating for Finance (`RECORD_EXPENSE`, `RECORD_INCOME`) including voice `"confirm"`/`"cancel"`, two-way Voice UX (auto-send SpeechRecognition + toggleable TTS replies + header `Voice` shortcut), and AI Provider Settings UI.
  - Verified: Backend `mvn -B test` (`27/27` passed), Frontend `pnpm typecheck`, `pnpm test` (`11` files, `14` tests passed), `pnpm build`, and live browser QA at `http://localhost:5173/` (`0` console errors, `0` unexpected 4xx/5xx responses).
- **Phase 6 — Refinement:**
  - **Offline Capture Queue & Sync Conflict UX:** Added `offlineQueue.ts` (`localStorage`-backed queue), offline/network-error fallback in `QuickCaptureModal`, automatic `online` reconnect sync in `App.tsx`, and the **Offline Capture Queue & Sync Conflicts** resolution panel in `CaptureInboxPage` (`Sync Now`, `Delete Duplicate`, `Keep & Dismiss`, `Discard`).
  - **Configurable Command Center Widgets:** Added **Customize** panel in `HomePage` (`widgetOrder`, `hiddenWidgets`, **Reset Default**) persisted via `PUT /api/v1/preferences` (`dashboardLayout`).
  - **Security, Accessibility & Performance Hardening:** Added explicit HTTP security headers in `SecurityConfig` (`X-Content-Type-Options`, `X-Frame-Options: DENY`, `Referrer-Policy`, `Permissions-Policy` with `microphone=(self)`, and `Content-Security-Policy`), added keyboard-focusable `"Skip to main content"` link + `#main-content` landmark in `AppShell`, and split feature routes with `React.lazy` + `Suspense` in `App.tsx` (reducing main entry bundle to `331.23 kB` / `95.12 kB` gzip).
  - Verified: Backend `mvn -B test` (`27/27` passed), Frontend `pnpm typecheck`, `pnpm test` (`12` files, `15` tests passed, including `offlineQueue.test.ts`), `pnpm build`, and live browser QA at `http://localhost:5173/` (widget customization persistence & reset, skip-to-content keyboard focus, `0` console errors, `0` 4xx/5xx responses).

## Next Tasks

- All planned phases (Phases 0–6) are complete. Optional future work: Learning Hub (`/learning`) and live Google/GitHub integration credentials in `.env` / `/integrations`.

## Known Issues / Notes

- Assistant supports `LOCAL_GROUNDED` (zero-key default) as well as Google Gemini, OpenAI-compatible, and local Ollama configured in `/settings`; voice input uses browser-native `SpeechRecognition` (`webkitSpeechRecognition` fallback) and replies use `window.speechSynthesis` when enabled.
- Live Google OAuth flows require `LIFEOS_GOOGLE_CLIENT_ID` and `LIFEOS_GOOGLE_CLIENT_SECRET` in `.env`.
