# LifeOS (v1.0)

**LifeOS** is a private, personal-first digital operating system bringing together universal capture, ideas, projects & tasks, research & documents, personal finances, reminders, external integrations, and a voice-enabled AI assistant in one responsive, PWA-ready web application.

- **Product Specification:** [PRODUCT_SPEC.md](./PRODUCT_SPEC.md)
- **Build History & Status:** [BUILD_STATUS.md](./BUILD_STATUS.md)
- **Architecture & Security:** [ARCHITECTURE.md](./ARCHITECTURE.md) · [SECURITY.md](./SECURITY.md)

---

## Tech Stack

- **Frontend:** React 18, TypeScript, Vite, Tailwind CSS, TanStack Query, React Router (lazy-loaded routes + PWA Service Worker)
- **Backend:** Java 21, Spring Boot 3.4, Spring Security, Flyway (`V1`–`V11`), OpenAPI
- **Data & Storage:** PostgreSQL 16 (authoritative relational store + GIN full-text search), MinIO / S3-compatible object storage

---

## Prerequisites & Local Setup (Windows)

### Prerequisites
- **Git**
- **JDK 21** (Eclipse Temurin)
- **Apache Maven 3.9+** (or included `mvnw.cmd`)
- **Node.js 20+ LTS** & **pnpm**
- **Docker Desktop** (for PostgreSQL 16 & MinIO)

### Quick Start

1. **Copy environment template:**
   ```powershell
   Copy-Item .env.example .env
   ```
   *(Optional)* Add `LIFEOS_GOOGLE_CLIENT_ID` and `LIFEOS_GOOGLE_CLIENT_SECRET` in `.env` if you want live Google OAuth integrations.

2. **Start PostgreSQL and MinIO:**
   ```powershell
   docker compose -f infra/docker-compose.yml --env-file .env up -d
   ```

3. **Run the Backend (`http://localhost:8080`):**
   ```powershell
   cd backend
   .\mvnw.cmd spring-boot:run
   ```
   - `spring-boot-devtools` is enabled for automatic restart on recompile.
   - Health check: `http://localhost:8080/actuator/health`
   - OpenAPI / Swagger UI (authenticated): `http://localhost:8080/swagger-ui.html`

4. **Run the Frontend (`http://localhost:5173`):**
   ```powershell
   cd frontend
   pnpm install
   pnpm dev
   ```

5. **Run Automated Tests:**
   - **Backend** (requires Docker for Testcontainers PostgreSQL):
     ```powershell
     cd backend
     .\mvnw.cmd test
     ```
   - **Frontend:**
     ```powershell
     cd frontend
     pnpm typecheck
     pnpm test
     pnpm build
     ```

---

## Complete Feature Guide & Step-by-Step Flows

### 1. Owner Bootstrap & Security Model
LifeOS is built for a single personal owner with Argon2id password hashing, `HttpOnly; SameSite=Lax` session cookies, SPA `XSRF-TOKEN` / `X-XSRF-TOKEN` CSRF protection, login rate limiting, and strict HTTP security headers (`CSP`, `X-Frame-Options: DENY`, `Referrer-Policy`, and `Permissions-Policy` allowing `microphone=(self)` for Voice).

**How to use it:**
1. Open `http://localhost:5173/` on first launch.
2. Complete the **Owner Bootstrap** screen with your email, display name, and password (defaults to `INR` currency and `Asia/Kolkata` timezone).
3. On future visits, sign in on the Login screen; use the **Sign out** button in the sidebar footer when done.

---

### 2. Command Center (`/`)
Your daily cockpit aggregating **Overdue Items**, **Due Today**, **Open Tasks**, **Inbox Triage Count**, **Today & Overdue Tasks**, **Due & Upcoming Reminders**, **Active Projects**, **Inbox & Ideas Triage**, **Recent Research**, and **Month-to-Date Finance**.

**How to use it:**
1. Open **Command Center** (`/`) after signing in.
2. Review top KPI cards and act directly on items:
   - Click **Done** next to any due/overdue task to complete it immediately.
   - Click **Done** or **Dismiss** on reminders.
   - Click **Quick Capture** in the header (or `+ Capture` in the top bar from any page) to record something without leaving your current view.
3. **Customize your layout:**
   - Click **Customize** in the top-right of Command Center.
   - Check/uncheck any of the 6 widgets to show or hide them, and use the **Up / Down** arrows to reorder them.
   - Changes persist automatically to PostgreSQL (`dashboardLayout` preferences). Click **Reset Default** anytime to restore the original layout.

---

### 3. Universal Capture Inbox (`/capture`) & Offline Queue
A fast landing pad for raw thoughts, links, notes, ideas, and tasks—with automatic URL normalization, duplicate-URL warnings, tag filtering, and offline queueing.

**How to use it:**
1. **Capture from anywhere:** Click **+ Capture** in the top bar (or use the inline input on `/capture`), choose a type (`General`, `Idea`, `Task`, `Note`, `Link`), add an optional URL or comma-separated tags, and submit.
2. **Duplicate protection:** If a submitted URL matches an existing inbox item, LifeOS flags the duplicate warning so you can review or delete duplicates.
3. **Offline Capture & Sync Conflict Resolution:**
   - If you submit a capture while offline (or when the backend is unreachable), LifeOS saves it to your local **Offline Capture Queue** (`localStorage`).
   - When connectivity returns, LifeOS automatically syncs pending items—or you can open `/capture` and click **Sync Now** in the **Offline Capture Queue & Sync Conflicts** banner.
   - If a synced item matches an existing URL, it is marked `CONFLICT` with **Delete Duplicate** or **Keep & Dismiss** actions.
4. **Triage & Convert:** Filter by status (`Inbox`, `Processed`, `Archived`, `All`), type, or tag, then convert any inbox item in 1 click using **To Idea**, **To Task**, **To Knowledge**, or **Archive** / **Delete**.

---

### 4. Project Studio (`/projects` & `/projects/:projectId`)
Manage your **Ideas Backlog**, **Projects** (with deterministic health scoring), **Tasks** (List & Kanban), **Milestones**, and **Project Notes**.

**How to use it:**
1. **Incubate Ideas (`Ideas Backlog` tab):**
   - Create raw ideas with problem statement, target user, potential value, and effort estimate (`SMALL`, `MEDIUM`, `LARGE`, `XL`).
   - Triage ideas through `CAPTURED` → `REVIEWING` → `ACCEPTED` / `PARKED` / `REJECTED`.
   - Click **Convert to Project** on an accepted idea to promote it into a full Project.
2. **Manage Projects (`Projects` tab & `/projects/:projectId`):**
   - Open any project to view its deterministic **Health Score** (`HEALTHY`, `AT_RISK`, `NEEDS_ATTENTION`, `INACTIVE`) with a human-readable explanation.
   - Use **Overview** to edit status/priority/dates, **Milestones** to track phases, **Notes** for project docs, and **Activity** for audit history.
3. **Track Tasks (`Tasks` inside a project or `All Tasks` tab):**
   - Switch between **List** view and **Kanban** view (`INBOX`, `TODO`, `IN_PROGRESS`, `BLOCKED`, `DONE`).
   - Drag and drop cards across Kanban columns or use status selectors; moving a task to `DONE` automatically sets `completedAt`.

---

### 5. Knowledge Hub / Research Vault (`/knowledge` & `/knowledge/:itemId`)
A structured vault for notes, bookmarks, and uploaded documents (PDF, DOCX, Markdown, plain text, CSV, JSON) stored in MinIO/S3 with automatic full-text extraction and bidirectional linking.

**How to use it:**
1. **Organize with Collections:** Create collections (e.g., *Architecture*, *Tax & Legal*, *Reading List*) in `/knowledge`.
2. **Save Notes, Bookmarks, or Files:**
   - Add a Markdown **Note** or **Bookmark** URL, or upload a **Document** (`.pdf`, `.docx`, `.md`, `.txt`, `.csv`, `.json`).
   - LifeOS stores the file in MinIO/S3 and runs `TextExtractionService` (displaying extraction status: `EXTRACTED`, `PARTIAL`, `FAILED`, `UNSUPPORTED`, or `NOT_APPLICABLE`) so file contents become searchable.
3. **Link Knowledge Together (`/knowledge/:itemId`):**
   - Open any item to read/edit its Markdown content, download attached files, and add **Links** to other Knowledge items or Projects—LifeOS automatically renders **Backlinks** on the target item.

---

### 6. Personal Reminders (`/personal`)
One-time and recurring reminders with timezone-aware scheduling.

**How to use it:**
1. Open **Personal** (`/personal`) and create a reminder with title, notes, date/time, and optional recurrence (`NONE`, `DAILY`, `WEEKLY`, `MONTHLY`).
2. Filter by `PENDING`, `DONE`, `DISMISSED`, or `ALL`.
3. Click **Done** on a recurring reminder to complete the current occurrence and automatically schedule the next occurrence in your configured timezone.

---

### 7. Finance Center (`/finance`)
A decimal-accurate (`BigDecimal` / `NUMERIC(18,2)`) personal finance ledger with accounts, categories, split transactions, bank CSV import, budgets, recurring rules, EMIs/liabilities, investments, and cash-flow reports.

**How to use it:**
1. **Accounts & Categories (`Accounts & Categories` tab):**
   - Create accounts (`BANK`, `CASH`, `CREDIT_CARD`, `WALLET`, `INVESTMENT`) with opening balances; default income/expense categories are seeded automatically, and you can add custom categories.
2. **Record Transactions (`Transactions` tab):**
   - Log `Expense`, `Income`, or `Transfer` entries. **Transfers** update account balances but are strictly excluded from Income/Expense totals.
   - Add **Split lines** across multiple categories when needed (validated to match total amount).
3. **Import Bank Statements (`CSV Import` tab):**
   - Upload a CSV file or paste CSV rows, map columns (`Date`, `Amount`, `Direction`, `Merchant`), and click **Preview**.
   - LifeOS computes SHA-256 + date/amount/direction duplicate checks before committing so duplicate rows are flagged before import.
4. **Budgets, EMIs & Investments (`Budgets, EMIs & Investments` tab):**
   - Set monthly category budgets and monitor spend vs. budget variance.
   - Define **Recurring Rules** and execute due rules into ledger transactions.
   - Track **Liabilities / EMIs** and **Investments** (`FD`, `RD`, `SIP`, `MUTUAL_FUND`, `STOCK`) with explicit `valueAsOfDate` and `valueSource`.
5. **Reports & Export (`Overview & Reports` tab):**
   - Inspect monthly KPIs, 6-month cash-flow trends, and click **Export CSV** for ledger portability.

---

### 8. AI + Voice Personal Assistant (`/assistant` & Top-Bar `Voice`)
Run LifeOS hands-free by voice or chat across your live workspace data, with smart risk-tiered autonomy.

**How to use it:**
1. **Configure your AI Provider (`/settings` → `AI Assistant & Voice Provider`):**
   - Choose **`Local Grounded (Zero-Key)`** (works immediately offline/without keys), **`Google Gemini`**, **`OpenAI-Compatible`**, or **`Local Ollama`** (`http://localhost:11434`).
   - Enter Model Name / Base URL / API Key (encrypted with AES-256-GCM at rest in PostgreSQL).
   - Toggle **Auto-run low-risk actions** and **Spoken voice replies (TTS)**, then click **Save AI Settings** and **Test Connection**.
2. **Talk or Type (`/assistant` or click `Voice` in the top bar):**
   - Click **Voice** in the top bar from anywhere in LifeOS to jump straight into listening mode (`/assistant?voice=1`), or click the microphone button in `/assistant`.
   - When you finish speaking, LifeOS auto-sends your transcript (`VOICE` mode) and speaks the reply aloud when **Voice On** (TTS) is enabled.
3. **Risk-Tiered Execution:**
   - **Low-risk actions auto-execute (`AUTO_EXECUTED`)** when enabled: e.g., *"Create task: File tax papers"*, *"Remind me to call the bank"*, *"Add idea: Voice macro shortcuts"*, *"Create note: Sprint retro"*, *"Capture: Check insurance renewal"*.
   - **High-risk Finance actions always require confirmation (`PENDING`)**: e.g., *"Log expense 250 for Coffee"* or *"Log income 50000 from Salary"* creates a `PENDING` proposal. Say **`"confirm"`** / **`"yes"`** by voice (or click **Approve & Execute**) to record it—or say **`"cancel"`** / click **Reject**.

---

### 9. External Integrations (`/integrations`)
Connect external Google and GitHub accounts with encrypted token storage and approval-gated writes.

**How to use it:**
1. Open **Integrations** (`/integrations`).
2. **GitHub:** Paste a Personal Access Token (PAT) and click **Connect GitHub**, then **Sync Now** to pull repositories, issues, and PRs.
3. **Google (Calendar, Gmail, Drive):** Once `LIFEOS_GOOGLE_CLIENT_ID` and `LIFEOS_GOOGLE_CLIENT_SECRET` are set in `.env`, click **Connect Google** to authorize OAuth scopes and sync Calendar events, Gmail threads, and Drive files.
4. **Synced Items & External Actions:** Browse synced records by tab (`All`, `Calendar`, `Gmail`, `Drive`, `GitHub`) and approve/reject any queued external write proposals (`CREATE_CALENDAR_EVENT`, `CREATE_GMAIL_DRAFT`, `BACKUP_TO_DRIVE`, `CREATE_GITHUB_ISSUE`).

---

### 10. Global Full-Text Search (`Ctrl+K` / `Cmd+K`)
Instant PostgreSQL full-text search across Inbox, Ideas, Projects, Tasks, Project Notes, Reminders, Knowledge Hub items (including extracted document text), and Finance Transactions.

**How to use it:**
1. Press `Ctrl+K` (or `Cmd+K` on macOS) or click **Search LifeOS…** in the top bar from any screen.
2. Type a query, optionally click entity-type filter chips, and use `Up`/`Down` + `Enter` (or click) to jump straight to the matching record.

---

### 11. Settings, Data Export & PWA (`/settings`)
Configure personal defaults, export all your data, inspect the audit log, and install LifeOS as a desktop/mobile PWA.

**How to use it:**
1. **Preferences:** Set Default Currency (`INR`, `USD`, `EUR`, etc.), Timezone (`Asia/Kolkata`, etc.), and Theme (`system`, `light`, `dark`).
2. **AI Assistant & Voice Provider:** Configure Gemini, OpenAI-compatible, Ollama, or Local Grounded settings and test the connection.
3. **Data Export & Portability:** Download `core.json`, `tasks.csv`, or `core.zip` (full JSON + CSV bundle + README).
4. **Security & Activity Audit Log:** Review recent logins, preference updates, exports, and assistant actions.
5. **PWA Shell:** Use your browser's **Install LifeOS** prompt to run LifeOS as a standalone app with static-shell caching (`/sw.js`).

---

## Recommended End-to-End Daily Flow

1. **Morning Check-in (`/` or `/assistant`):** Click **Voice** and ask *"Summarize my day"* to hear your overdue/today tasks, reminders, inbox count, and month-to-date finance balance.
2. **Fast Capture Throughout the Day (`+ Capture` or `Voice`):** Capture links, thoughts, or voice commands (*"Create task: ..."*, *"Log expense 180 for Lunch"* -> *"confirm"*).
3. **Midday Triage (`/capture`):** Sync any offline captures, resolve duplicate-URL warnings, and convert inbox items into **Ideas**, **Tasks**, or **Knowledge Hub** notes.
4. **Deep Work (`/projects` & `/knowledge`):** Move tasks across the **Kanban** board, check project health, and link notes/PDFs in the **Research Vault**.
5. **Weekly Review (`/finance`, `/personal`, `/settings`):** Review budgets & cash flow, complete recurring reminders, and export a `core.zip` backup anytime.
