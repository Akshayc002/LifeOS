# ADR-0001: Modular Monolith & Cookie-Based Session Authentication

- **Date:** 2026-11-27
- **Status:** Accepted

## Context

LifeOS is a personal-first web application used across Windows desktop and Android devices by one primary user, with clean boundaries to allow optional multi-user extension later. We need a maintainable architecture and a secure authentication mechanism that avoids storing bearer tokens in browser `localStorage`.

## Decision

1. **Modular Monolith:** Build a single Spring Boot 3.x backend organized by domain packages (`identity`, `capture`, `projects`, `knowledge`, `finance`, `learning`, `personal`, `integrations`, `assistant`, `files`, `audit`, `shared`) and a separate React + Vite frontend.
2. **Session Cookie Auth:** Use Spring Security stateful sessions stored in HTTP-only, `SameSite=Lax` cookies (`Secure` in production), paired with CSRF token protection and Argon2id password hashing. Frontend and backend are served under the same origin (Vite proxy in dev, reverse proxy in production).

## Consequences

- **Pros:** Zero distributed-systems overhead; transactional integrity across modules; no JWTs exposed to XSS via `localStorage`; instant session revocation on logout.
- **Cons:** Requires same-origin routing (or explicit CORS + `SameSite=None; Secure` if ever split across domains) and sticky/shared session storage if horizontally scaled later (Spring Session JDBC can be added trivially if needed).
