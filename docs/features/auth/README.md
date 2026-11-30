# Feature: Sign-up and sign-in (auth)

**Roadmap:** row 1 in [`docs/roadmap.md`](../../roadmap.md) · **Status:** in progress (stages 01, 01b, 02 done)

## Goal
A guest can register and log in with email and password, gets a JWT, and the backend lets in only the right role:
public endpoints are open, private ones need a token, admin ones need the `ADMIN` role.

## Scope
- `users` table (Flyway migration), `User` entity and repository.
- One error format for the whole API (`@RestControllerAdvice`).
- `POST /api/auth/register`, `POST /api/auth/login` — BCrypt password hashes, JWT with the role in its claims.
- Spring Security: public / user / admin endpoints, `401` without a valid token, `403` without the role.
- `GET /api/users/me` — the first private endpoint (current user).
- Frontend: login and registration pages, token storage, logout, EN/KO/RU texts.

## Scope out
- Profile update, preferred language, admin user list, block/activate users → feature "Profile and user management".
- How the first admin account appears (seed or config) → decided in "Profile and user management" or "Deploy".
- Password recovery, email confirmation, SNS login → not in the MVP (PRD → "At a glance" → out of scope).

## Acceptance criteria (feature level)
From the spec's testing checklist ("Authentication tests", "Role access tests"):
1. Register with valid data → `201`; with a duplicate email → `409`; with an invalid email or a short password → `400`
   with `validationErrors`.
2. Login with valid credentials → `200` with a JWT; with a wrong password → `401`.
3. A private endpoint without a token (or with a bad one) → `401`; a user on an admin endpoint → `403`.
4. Passwords are stored as BCrypt hashes and never appear in any response.
5. All errors use one JSON format: `timestamp`, `status`, `error`, `message`, `path`, `validationErrors`.
6. A guest can register and log in from the web page in English, Korean or Russian, and log out.

## Stages
One stage = one task = one branch = one PR. Backend stages 01–04 are written by **Slava** (tests first by the
tester agent; stage 01b has no new tests); stage 05 is written by the **frontend-dev agent**.

| # | Stage | Writes the code | Tests first | Status |
|---|---|---|---|---|
| 01 | [Users table](01-users-table.md) | Slava | tester | done |
| 01b | [Lombok on entities](01b-lombok.md) | Slava | none (existing tests) | done |
| 02 | [Registration and error format](02-registration.md) | Slava | tester | done (PR open) |
| 03 | [Login and JWT](03-login-jwt.md) | Slava | tester | draft |
| 04 | [Protected endpoints and roles](04-protected-endpoints.md) | Slava | tester | draft |
| 05 | [Login and registration pages](05-frontend-pages.md) | frontend-dev agent | — (lint, build, eye check) | draft |

Stages are `draft` until Slava approves each one right before it starts (the task-writer re-checks it against the
code that exists by then).

## Status
- **Done:** hub and stage drafts written (2026-11-23). Stage 01 — `users` table, `User`, enums, repository
  (2026-11-29, PR #7 merged, reviewer PASS).
  Stage 01b — Lombok, `User` on `@Getter`/`@Setter` (2026-11-29, PR #8 merged, reviewer PASS).
  Stage 02 — registration, one error format, Spring Security with register and health open (2026-12-01, PR open;
  34 tests green; review: 6 criteria PASS, the three extra gaps it found are fixed).
- **Left:** stages 03–05.
- **Risks / open questions:**
  - Stage 03: a password over 72 bytes (37+ Cyrillic letters) still gets `500` — fix it there (see
    [`02-registration.md`](02-registration.md) → "Status"); login must normalize the email the same way as register.
  - The `409` handler for database constraint errors always says "email already exists" — tell the causes apart when
    new tables come.
  - New dependencies need Slava's choice (AGENTS.md → "Stop and ask"): the JWT library in stage 03, a router in
    stage 05. Each stage file lists its question.
  - Spring Security is in since stage 02 (register and health open, everything else closed) — stage 04 must keep
    `/actuator/health`, register and login open.

## Sources
- PRD: [`docs/PRD.md`](../../PRD.md) → "At a glance", "Decisions"
- Spec details: [`docs/reference/technical-spec.md`](../../reference/technical-spec.md) → "4. Functional Requirements"
  → "Authentication and Authorization"; "6. Backend Requirements" → "Authentication and Authorization",
  "Error Handling"; "7. Database Design" → "User"; "8. API Endpoints" (`/api/auth/*`); "11. Validation Rules"
  → "Authentication"; "13. Testing Checklist".

## Decisions
- 2026-11-23, Slava: the first feature is auth only. Tables for categories, events and bookings come with their
  own features.
- 2026-11-23, Slava: five small stages, each clearly marked who writes the code.
- 2026-11-23, Slava (stage 01): `users.id` is `bigint` identity; `role` and `status` are limited by `CHECK`
  constraints in the migration.
- 2026-11-29, Slava: no Lombok in stage 01 (getters by hand; the stage does not allow `pom.xml`). Lombok comes as its
  own small stage before stage 02 — Slava's choice then, `@Getter` only on entities (never `@Data`).
- 2026-11-29, Slava (stage 01b): Lombok `optional`, version from Spring Boot, `annotationProcessorPaths` in
  `maven-compiler-plugin` (needed since JDK 23). Entities: `@Getter` on the class, `@Setter` only on fields that may
  change (never on `id`), never `@Data`.
- 2026-11-29, Slava (stage 02): the full `spring-boot-starter-security` already in stage 02 (for BCrypt), with a
  minimal `SecurityFilterChain`; `validationErrors` is a list of `{field, message}`; email lowercased in the service,
  spaces cut in the request record.
- 2026-12-01, Slava (stage 02): the gaps found in review are fixed in the same stage; the 72-byte password case for
  non-Latin letters is accepted until stage 03.
