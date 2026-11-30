# Retro — what went wrong and what we changed

One entry per lesson, newest first. 3–5 lines: what happened → why it was not caught → what changes (best: a new
check, not a new "be careful" sentence). Written by the agent of the stage in the same PR, before Slava merges
(AGENTS.md → "Work protocol"); also after any surprise outside a stage.

## 2026-12-01 — Green tests, but three wrong status codes (auth-02)

- **What happened:** all 27 tests were green and every criterion passed, yet the reviewer found three requests that
  got the wrong code: a password over 72 bytes → `500` (BCrypt limit), a name longer than its column → a false `409`
  "email already exists", `GET` / `text/plain` → `500`. A catch-all `Exception` handler hid them all as `500`.
- **Why not caught earlier:** the stage and the tests listed only the rules from the spec (required, email, min 8);
  nobody checked the edges set by the database columns, by BCrypt and by Spring MVC itself.
- **What changes:** the tester adds edge tests for every request DTO: each text field at column size + 1, the wrong
  HTTP method, the wrong `Content-Type`. Also: the agent told the reviewer a risk was "accepted" before Slava decided —
  a risk is accepted only by Slava's answer, written into the stage file.

## 2026-11-29 — Lombok compiled green but generated nothing (auth-01b)

- **What happened:** Lombok was added to `pom.xml` as a dependency only. `compile` and IntelliJ were fine, but
  `javap` on `User.class` showed no getters: since JDK 23 javac runs annotation processors only when configured
  (`annotationProcessorPaths`). Spotless then failed once on a blank line before `}`.
- **Why not caught earlier:** no test or code calls a `User` getter yet, so a green build proved nothing; IntelliJ
  uses its own Lombok plugin and shows getters anyway.
- **What changes:** the stage named the trap and checked the class file with `javap` (criterion 4). Stage 02 will be
  the real check: its code calls the getters, so a missing processor breaks the build. The lock also blocks an
  agent's `git add <path in backend/src/main/>`, so Slava makes the code commit of every backend stage himself.

## 2026-11-29 — First backend stage: auth-01 users table

- **What happened:** tests first, then Slava's migration, entity and repository — green, reviewer PASS. Three red runs
  were not about the code: Docker Desktop was not running (twice), and Spotless failed at the end of `verify`.
  IntelliJ did not see `backend/` as a Maven project until `pom.xml` was added (sync worked only with "Bundled Maven 3").
- **Why not caught earlier:** the setup notes do not say "Docker running" and "`spotless:apply` first"; the red output
  is long, and the real cause is only in the last `Caused by:`.
- **What we missed in the tests:** `UsersTableTest` checks the table with plain SQL and inserts timestamps by hand, so it
  cannot see that the entity never fills `created_at` / `updated_at` — stage 02 must cover a real `save()`.
- **CI was red, local was green:** IntelliJ had staged the new files while they were still empty; the agent committed
  only the staged versions (an empty `V1` — Flyway "applied" it in 2 ms, then `relation "users" does not exist`).
  Fixed by a follow-up commit.
- **What changes:** Slava runs `.\mvnw spotless:apply; .\mvnw verify`; stage 02 gets a test that saves a `User`
  through the repository; before a commit the agent checks `git diff HEAD --stat` is empty for the stage files (what
  is committed = what was verified).

## 2026-11-23 — Why the Codex lock did not block, and the fix (roadmap item 0)

- **What happened:** Codex on Windows runs hooks through `powershell.exe -Command`, which turns our exit code `2` into
  `1`; Codex treats `1` as "hook failed" and lets the edit through.
- **Why not caught earlier:** we tested the script by running it ourselves (exit 2 was there), never through the shell
  the agent actually uses.
- **What changes:** the script answers Codex with JSON on exit 0 (not damaged by any shell); shell commands are locked
  too; bad input closes the lock. New check: `node scripts/protect-backend-main.test.mjs` runs the Codex examples through
  `powershell.exe`, like Codex does. Live re-check: blocked on Claude Code, Codex and Cursor.
- **Details:** [`agents-setup.md`](agents-setup.md) → "Fixed: the lock works on all three".

## 2026-11-23 — The Codex lock did not block (step 4)

- **What happened:** in the rules check Codex refused to edit `backend/src/main/` when asked — but when Slava allowed
  one direct attempt, the edit went through. Codex logged `hook: PreToolUse Failed`; the edit was reverted at once.
- **Why not caught earlier:** the lock script was tested only on Claude Code (step 3) and by feeding it input by hand.
  Our script answers `Blocked` with exit code 2; this Codex build (Windows, 0.169.0-alpha) did not treat that as a block.
- **What changes:** roadmap item 0 — the script also answers in the JSON form (`permissionDecision: "deny"`) from the
  Codex hooks docs, shell commands get a lock too, then the lock check is repeated on Codex and Claude Code.
  Until then the rule in `AGENTS.md` and PR review protect `backend/src/main/` on Codex.
- **Details:** [`agents-setup.md`](agents-setup.md) → "Finding: the Codex lock did not block".

## 2026-11-23 — A task contradicted itself (step 4)

- **What happened:** the trial task asked to remove unused starter files but did not allow changes in
  `frontend/public/`, so all three agents left `public/icons.svg`.
- **What changes:** a stage that deletes files lists them and allows them (`write-task` skill; see
  [`features/auth/05-frontend-pages.md`](features/auth/05-frontend-pages.md)).
