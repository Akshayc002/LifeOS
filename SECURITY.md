# LifeOS Security & Privacy

LifeOS handles private notes, documents, personal financial records, and future OAuth credentials. Security controls are enforced on the backend.

## Threat Model & Core Controls

1. **Single-User Personal Account:**
   - Public self-registration is disabled.
   - An initial setup/bootstrap creates the single primary user account.
   - Passwords are hashed with **Argon2id** (via Spring Security `Argon2PasswordEncoder`).
2. **Session & Transport Security:**
   - Stateful `HttpOnly`, `SameSite=Lax` session cookies (`Secure=true` in deployed HTTPS environments via `LIFEOS_COOKIE_SECURE=true`).
   - CSRF protection enabled on state-changing endpoints (`CookieCsrfTokenRepository`).
   - TLS required in any non-local deployment.
3. **Authorization & Isolation:**
   - Default-deny Spring Security filter chain (only `/actuator/health`, login/bootstrap status, and static assets are public).
   - Every owned record includes `owner_user_id`, checked server-side on every read/write/delete.
4. **Secrets & Credentials:**
   - Secrets and credentials are supplied via environment variables and never committed to Git.
   - OAuth tokens (Phase 4) will be encrypted at rest (AES-GCM) and never returned to the browser.
5. **File Upload Safety (Phase 2+):**
   - Enforce maximum file size and inspect file signatures/magic bytes server-side; never trust client-supplied MIME types.
6. **Auditability:**
   - Sensitive events (login, preference updates, exports, deletions, imports, and assistant-approved writes) are recorded in `audit_events`.
7. **Logging Hygiene:**
   - Never log passwords, session IDs, tokens, or full financial account details.
