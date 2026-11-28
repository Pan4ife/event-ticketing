---
id: auth-02
feature: auth
title: Registration and error format
writer: Slava
tests: tester
area: backend
branch: task/auth-02-registration
status: approved
---

Feature hub: [`README.md`](README.md)

## Who writes what
- Production code (`backend/src/main/`, `backend/pom.xml`): **Slava** — DTOs, controller, service, global error
  handler, a minimal security config, timestamps on `User`, the starter in `pom.xml`.
- Tests first (`backend/src/test/`): **tester agent**.
- Help: **mentor** · Review: **reviewer** · Merge: **Slava**

## Goal
A guest can register with `POST /api/auth/register`; the password is stored as a BCrypt hash; every API error
comes back in one JSON format. Spring Security is in the project from now on, with registration and health open.

## Context
- PRD: `docs/PRD.md` → "Scope".
- Details: `docs/reference/technical-spec.md` → "4. Functional Requirements" → "Authentication and Authorization"
  (BCrypt); "6. Backend Requirements" → "DTOs and Request Models" (`RegisterRequest`, `UserResponse`),
  "Validation", "Error Handling"; "8. API Endpoints" → `POST /api/auth/register`; "11. Validation Rules"
  → "Authentication"; "12. Error Handling" (400, 409).
- Earlier stages: [01 Users table](01-users-table.md), [01b Lombok](01b-lombok.md).
- What exists now: `users` table ([`V1__create_users.sql`](../../../backend/src/main/resources/db/migration/V1__create_users.sql));
  `User` with `@Getter`/`@Setter` ([`User.java`](../../../backend/src/main/java/io/github/pan4ife/eventticketing/domain/User.java));
  `UserRepository extends JpaRepository<User, Long>` with no own methods.
- **Gap from stage 01:** `created_at` / `updated_at` are `NOT NULL` (V1, lines 10–11), but nothing fills them, so the
  first `save()` fails. Slava fills them in the entity — JPA `@PrePersist` / `@PreUpdate` or Hibernate
  `@CreationTimestamp` / `@UpdateTimestamp`, his choice while coding. No new migration.
- Contract the tests rely on:
  - Request: `{"email", "password", "firstName", "lastName"}`. Email required and valid; password required, at
    least 8 characters; first and last name required.
  - Email is trimmed and lowercased before the duplicate check and before saving: `Ann@X.com` is stored as
    `ann@x.com`, and a later `ann@x.com` gets `409`.
  - `201` → `{"user": {"id", "email", "firstName", "lastName", "role": "USER"}}`. No password or hash anywhere.
    (Stage 03 adds a `token` field next to `user`.)
  - Duplicate email → `409`. Invalid body → `400`.
  - Error body: `{"timestamp", "status", "error", "message", "path", "validationErrors"}`;
    `validationErrors` only on `400`, a list of `{"field", "message"}` (one entry per broken rule, so one field
    can have two entries).
  - Security: `POST /api/auth/register` and `GET /actuator/health` work without any login. Everything else may be
    closed for now; tokens, `401`/`403` and roles are stages 03–04.

## Decisions (Slava, 2026-11-29)
1. BCrypt: the full `spring-boot-starter-security` now (version from Spring Boot 4.2.0, which manages Spring
   Security 7.2.0). Because the starter closes every endpoint by default
   ([Spring Boot docs](https://docs.spring.io/spring-boot/reference/web/spring-security.html)), this stage adds
   one `SecurityFilterChain` bean: register and health open, CSRF off (a stateless JSON API; with CSRF on, every
   POST without a token gets `403`), no sessions; and a `PasswordEncoder` bean for BCrypt.
2. `validationErrors`: a list of `{"field", "message"}` — no error is lost when one field breaks two rules.
3. Email: lowercased in the service; login (stage 03) does the same before searching. Spaces around the email
   are accepted: they are cut before validation (in the request record), because `@Email` rejects spaces
   (Slava, 2026-11-29, after the tester found it).
4. Lombok first as its own stage — done in [01b](01b-lombok.md).

## Allowed / not allowed (on top of AGENTS.md)
- Allowed to change: `backend/src/main/java/**`, `backend/pom.xml` (only `spring-boot-starter-security`),
  `backend/src/test/**`.
- Not allowed: JWT, login, own authentication filters, role rules (stages 03–04); new migrations.
- Agents explain, write tests in `backend/src/test/`, review. They do not edit `backend/src/main/` or `pom.xml`.

## Acceptance criteria
1. [auto] `./mvnw verify` is green (including ArchUnit, Spotless and the existing `HealthEndpointTest` — health
   stays open with Spring Security on).
2. [auto] Test `RegistrationTest` (written first): valid body → `201` with the `user` fields above, `role` `USER`,
   and no `password`/`passwordHash` in the body; same email again → `409` in the error format; the same email in
   other letter case → `409`; invalid email → `400` with a `validationErrors` entry for `email`; 7-character password →
   `400` with an entry for `password`; missing first/last name → `400` with entries for them.
3. [auto] The same test reads the row with `JdbcTemplate`: `email` is lowercased; `password_hash` is not the raw
   password and is a BCrypt hash (`$2a$`/`$2b$`/`$2y$`, an optional `{bcrypt}` prefix allowed); `role` is `USER`,
   `status` is `ACTIVE`, `created_at` and `updated_at` are set.
4. [judge] Layers: the controller only validates (`@Valid`), calls one service method and returns a DTO; the
   service normalizes the email, checks the duplicate and hashes the password; one `@RestControllerAdvice` builds
   every error (including unreadable JSON → `400` and an unexpected error → `500` in the same format).
5. [judge] A duplicate that slips past the service check (two requests at once) still ends as `409`, not `500`
   (the unique constraint from stage 01 is handled).
6. [judge] Changed files: DTO records, controller, service, error handler and its response record, security config,
   `User.java` (timestamps), `UserRepository` (a lookup by email if needed), `pom.xml` (one dependency), the test.

## Check by eye (Slava)
- [ ] `curl -i -X POST localhost:8080/api/auth/register -H "Content-Type: application/json" -d "{...}"` → `201`;
      the same again → `409` with the error JSON; a 7-character password → `400` with `validationErrors`.

## Out of scope
- Token in the response, login → stage 03. Protecting endpoints, `401`/`403`, roles → stage 04.
- Localized error messages (`Accept-Language`) → feature "Multilanguage".

## Status
- **Done:** decisions taken; stage re-checked against the code of stages 01 and 01b; approved by Slava (2026-11-29).
  Tests first (tester): `RegistrationTest` (12 tests, MockMvc + `JdbcTemplate`) and `RegistrationConcurrencyTest`
  (10 parallel registrations, 5 rounds, real server). `./mvnw verify`: 27 tests, 13 failures — exactly the new ones,
  red for the right reason (`expected: 201 but was: 404`, no endpoint yet); old tests green.
- **Left:** Slava's code, `verify`, review.
- **Risks / questions:** with Spring Security on, an error that reaches Spring Boot's `/error` page can come back as
  `401` instead of `400`/`500` — the error handler should answer every error itself.
