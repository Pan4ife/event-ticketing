---
id: auth-01b
feature: auth
title: Lombok on entities
writer: Slava
tests: none          # no new tests: the existing ones (verify) are the check
area: backend
branch: task/auth-01b-lombok
status: done
---

Feature hub: [`README.md`](README.md)

## Who writes what
- Production code: **Slava** — `backend/pom.xml` (Slava's file, AGENTS.md → "Who writes what"; this stage allows
  it) and `User.java`.
- Tests first: none — no new tests; the existing tests in `backend/src/test/` are the check and stay unchanged.
- Help: **mentor** (explains Lombok and annotation processing; never writes) · Review: **reviewer** · Merge: **Slava**

## Goal
Lombok is in the build and `User` uses `@Getter` instead of hand-written getters; behaviour does not change.

## Context
- `tech` — no product section; the PRD and the spec do not mention Lombok.
- Hub → "Decisions", 2026-11-29: no Lombok in stage 01; Lombok comes as its own small stage before stage 02,
  `@Getter` only on entities, never `@Data`.
- Code: `backend/pom.xml` (parent `spring-boot-starter-parent` 4.2.0, line 8; no Lombok yet);
  `backend/src/main/java/io/github/pan4ife/eventticketing/domain/User.java` (before the stage: 10 hand-written
  getters, 9 setters — `id` has no setter).
- Slava, 2026-11-29: do this stage now, with these details:
  - **Version:** not written in `pom.xml`. Spring Boot 4.2.0 manages it: `lombok.version` = 1.18.48 in
    `spring-boot-dependencies-4.2.0.pom` (line 129 in the local Maven cache).
  - **Dependency:** `org.projectlombok:lombok` with `<optional>true</optional>`, no version — the same as Spring
    Initializr generates for Boot 4.2 (https://start.spring.io). Optional dependencies are not packed into the Spring
    Boot jar by default (https://docs.spring.io/spring-boot/maven-plugin/packaging.html — "optional dependencies are
    not included by default"). Slava let the agent choose this. (Lombok's own page suggests `provided` scope
    instead, https://projectlombok.org/setup/maven; both keep Lombok out of the jar, `optional` matches Initializr.)
  - **Annotation processor:** since JDK 23, javac does not run processors found on the classpath by default
    (JDK 23 release notes, JDK-8321314: https://www.oracle.com/java/technologies/javase/23-relnote-issues.html).
    Lombok's page says adding it as an annotation processor "is mandatory starting with JDK23"
    (https://projectlombok.org/setup/maven). So `maven-compiler-plugin` in `backend/pom.xml` gets, at plugin level
    (one block covers `compile` and `testCompile`):
    `<configuration><annotationProcessorPaths><path><groupId>org.projectlombok</groupId><artifactId>lombok</artifactId></path></annotationProcessorPaths></configuration>`.
    No `<version>` in the path — "Optional - taken from dependency management if not specified"
    (https://maven.apache.org/plugins/maven-compiler-plugin/compile-mojo.html#annotationProcessorPaths; Boot 4.2.0
    uses maven-compiler-plugin 3.16.0). No plugin `<version>` either — it comes from the Boot parent. The parent
    already sets `<parameters>true</parameters>` for this plugin; plugin-level config merges with it.
  - **`User.java`:** `@Getter` on the class, all hand-written getters removed. Setters: `@Setter` on each field
    that may change (all except `id`), hand-written setters removed — Slava changed his first choice ("setters by
    hand") during the stage, 2026-11-29: the class is shorter and still shows which fields may change. Never
    `@Data`, never `@Setter` on the class or on `id`, no other Lombok annotations in this stage.

## Allowed / not allowed (on top of AGENTS.md)
- Allowed to change: `backend/pom.xml`;
  `backend/src/main/java/io/github/pan4ife/eventticketing/domain/User.java`; docs by the "Work protocol".
- Not allowed: any other file in `backend/src/main/`; any test change; `lombok.config`; any other dependency or
  plugin; other entities (there are none yet).
- Agents explain and review. They do not edit `backend/src/main/`; `pom.xml` only when Slava says yes for that
  one change (AGENTS.md → "Who writes what").

## Acceptance criteria
1. [auto] `cd backend && ./mvnw verify` is green — all existing tests (incl. `UsersTableTest`, `ArchitectureTest`)
   and Spotless pass, and no test file was changed.
2. [judge] `backend/pom.xml`: `org.projectlombok:lombok` is a dependency with `<optional>true</optional>` and no
   `<version>`; `maven-compiler-plugin` has `annotationProcessorPaths` with lombok at plugin level, with no versions
   (neither the path nor the plugin).
3. [judge] `User` has `@Getter` on the class and no hand-written getters or setters; `@Setter` sits on the 9 fields
   except `id`; no `@Data`, no class-level `@Setter`, no other Lombok annotations.
4. [judge] The generated getters exist. No existing test or production code calls a `User` getter
   (`UsersTableTest` uses plain SQL via `JdbcTemplate`; Hibernate reads fields because `@Id` is on a field), so a
   green `verify` alone does not prove it. After `verify`, the reviewer runs
   `javap -p backend/target/classes/io/github/pan4ife/eventticketing/domain/User.class` and confirms it lists
   all 10 getters (`getId`, `getEmail`, `getFirstName`, `getLastName`, `getPasswordHash`, `getCreatedAt`,
   `getUpdatedAt`, `getPreferredLanguage`, `getRole`, `getStatus`) and the 9 setters, and no `setId`.
5. [judge] Changed files: `backend/pom.xml`, `User.java`, and docs (this stage file, the hub, `docs/roadmap.md` if
   needed, `docs/retro.md`).

## Check by eye (Slava)
- [ ] IDE setup, not a criterion: IntelliJ has the Lombok plugin bundled; turn on Settings → Build, Execution,
      Deployment → Compiler → Annotation Processors → "Enable annotation processing".
- [ ] IntelliJ shows no red on `user.getEmail()` written in any scratch spot (do not commit it).
- [ ] Optional: `javap -p backend/target/classes/io/github/pan4ife/eventticketing/domain/User.class` lists the
      getters.

## Out of scope
- `@Builder`, constructors, `@Data`, class-level `@Setter` — not planned (hub → "Decisions").
- Auto-fill of `created_at` / `updated_at` and email case-sensitivity → stage 02 (risks in
  [`01-users-table.md`](01-users-table.md) → "Status").
- Any other dependency (BCrypt, JWT, Spring Security) → stages 02–04.

## Status
Updated by whoever works on the stage, after each step (tests written, code green, review done).
- **Done:** stage file written and approved by Slava (2026-11-29). `User.java` — Slava; `pom.xml` — the agent, at
  Slava's request for that one change (his first version had no `annotationProcessorPaths`: compile was green but
  `javap` showed no getters). `./mvnw verify` green: 14 tests, Spotless; `javap` lists 10 getters, 9 setters, no
  `setId` (2026-11-29).
- **Review:** reviewer PASS, 5/5 criteria (2026-11-29); the removed lines
  of `User.java` were checked by `git diff main`: only getters and setters.
- **Left:** PR, Slava merges.
- **Risks / questions:**
  - On JDK 25 the build prints `WARNING: sun.misc.Unsafe::objectFieldOffset has been called by
    lombok.permit.Permit` — a JDK warning about Lombok's use of an internal API; the build is not affected. Watch
    Lombok releases when the JDK removes that method.
  - Once `annotationProcessorPaths` is set, javac looks for processors only there
    (maven-compiler-plugin docs, link above). A later processor (e.g. `spring-boot-configuration-processor`) must be
    added to the same list.
