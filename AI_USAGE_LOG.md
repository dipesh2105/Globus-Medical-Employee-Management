# AI Usage Log

## Tool
GitHub Copilot (MAI Code 2 Flash)

## Project prompts and outputs

### 1. Initial application setup
- Prompt: "Build and run a full-stack employee management application."
- AI output: Generated Angular SPA, Spring Boot API, MySQL schema, JWT authentication, employee CRUD, reports, and export services.
- Review/modification: The implementation was reviewed and adapted to the workspace structure, existing package versions, Docker Compose, proxy configuration, and Flyway migrations. Generated credential and database assumptions were validated against the runtime environment.
- Learning: Application planning must separate frontend task ownership, backend runtime ownership, and emulator startup to avoid duplicate processes.

### 2. Branding correction
- Prompt: "The application name is Globus Medical."
- AI output: Updated visible shell, login, and browser title strings.
- Review/modification: Verified that no old brand text remained in frontend source and rebuilt Angular.
- Learning: Brand names must be checked across shell, login, metadata, accessibility labels, and browser title.

### 3. Database and local runtime troubleshooting
- Prompt: "Run the full application with database" and later login failures.
- AI output: Diagnosed port conflicts, MySQL credentials, Docker remapping, backend startup, and live endpoint checks.
- Review/modification: Preserved MySQL80 and moved the application database to Docker port 3307. Added environment overrides and verified login and API health.
- Learning: Container and host database ports must be controlled explicitly, and credential changes should be validated with direct database and HTTP checks.

### 4. Employee seed data
- Prompt: "Add 20 data into employee table."
- AI output: Generated 20 realistic, valid employee records with departments, statuses, and unique emails.
- Review/modification: Preserved the existing record and verified total, status distribution, unique constraints, and soft-delete behavior.
- Learning: Seed data must respect schema constraints and be validated independently of the API.

### 5. Assessment gap review
- Prompt: "Read the assessment use-case document and check all conditions."
- AI output: Extracted requirements and compared code, tests, APIs, UI, security, documentation, and runtime behavior.
- Review/modification: Prioritized missing features and used evidence from live smoke tests instead of assuming code presence meant correct behavior.
- Learning: Assessment compliance requires implementation evidence plus runtime and test evidence.

### 6. Gap implementation
- Prompt: "Fill all assessment gaps."
- AI output: Added database-backed users, BCrypt authentication, login validation, remember-user, idle logout, debounced filtering, date validation, role visibility, Material imports, and documentation.
- Review/modification: All generated changes are being verified with Angular build, Maven tests, database checks, and login/API smoke tests.
- Learning: Security and session changes must be validated across frontend routing, JWT claims, Spring Security, and MySQL data.

---

## Session 2: Requirements audit and gap closure (Claude Code)

### Tool
Claude Code (Claude Opus 5.5) in the VS Code extension.

### 7. Requirements audit
- **Prompt:** "Read the document properly and check all the requirements are fulfilled or not?" (attached: *Application Developer Skill Assessment, Key Use Cases* PDF)
- **AI output:** Read all backend, frontend, migration, test and doc files, ran `ng build`, and produced a per-use-case pass/fail table. The main gaps it found:
  - No column sorting (the UI hard-coded `name,asc`)
  - Plain HTML tables instead of `mat-table`
  - Template-driven instead of Reactive employee form, and no phone validation
  - No success toasts
  - No warning before idle logout, and no token refresh
  - Expired tokens never redirected to login
  - PDF had no date and no real table layout
  - Role-based menu showed Reports to every role, and the backend had no role checks
  - No foreign key in the schema
  - README described a non-existent in-memory login
- **Review/modification:** I checked the flagged items against the code myself before accepting them. For example, I confirmed the guard only tested `!!localStorage.getItem(...)` and that `MatTableModule` was imported but unused. I also confirmed that the session-6 log entry claiming "Material imports" and "role visibility" was overstated.
- **Learning:** An earlier AI summary can claim a feature is done when it only exists as an import. The audit has to read the templates and check runtime behaviour.

### 8. Implement all gaps
- **Prompt:** "Implement all of these"
- **AI output:**
  - **Backend:**
    - Flyway `V3__departments_and_roles.sql`: `departments` table, FK `employees.department → departments.name`, CHECK on `users.role`, read-only `j.doe` user
    - `Department` entity, repository and `GET /api/departments`
    - `POST /api/auth/refresh`
    - Role rules in `SecurityConfig`: USER gets read-only GETs; ADMIN gets writes and reports
    - `@Pattern` phone validation
    - `createdAt` in the response DTO
    - Monthly aggregation query (`year()`/`month()` HQL)
    - Rewritten PDF export: header, generated date, filter summary, grid table, page numbers
    - Excel export with styled, frozen, auto-filtered header
    - Removed the unused `APP_AUTH_*` settings
  - **Frontend:**
    - Material theme
    - `mat-table` + `matSort` (server-side) + `mat-paginator` on both screens
    - Employee form moved into a `MatDialog` with Reactive Forms and custom `phoneValidator`/`notBlankValidator`; server field errors mapped inline
    - `MatSnackBar` toasts
    - Confirm dialog for delete
    - Idle-warning dialog with countdown
    - Expiry-aware `isAuthenticated`, sliding token refresh, interceptor that signs out on 401
    - `adminGuard`/`loginGuard`
    - Material date-range picker with `dateRangeValidator`
    - "Added by month" panel
    - Lazy-loaded feature routes
  - **Tests:** 26 new backend tests, including a MockMvc role-authorization suite, and 13 new frontend tests.
- **Review/modification:**
  - **FK design:** I chose an FK on the existing `department` name column rather than a surrogate `department_id`. This avoids rewriting the employee API and the existing data. New departments typed in the form are created first with `saveAndFlush`, so the FK always holds. MySQL's case-insensitive collation means "engineering" resolves to the stored "Engineering" row. A unit test covers this.
  - **New migration, not an edited one:** Data already ran V1 and V2, and Flyway checksums would fail if those files changed.
  - **A real bug the tests caught:** In the AI's first PDF version, the "No records match" text was drawn inside the header row, overlapping it. A new test failed, and the y-offset was fixed.
  - **Bundle size:** The first Material build was 947 kB initial, close to the 1 MB error budget. Lazy-loading the Employees and Reports routes cut it to 657 kB. The warning budget was raised to 800 kB because the rest is Material code that the login page and session dialogs need up front.
  - **Sass:** A deprecation warning about `mat.theme` mixed with declarations was fixed by moving the mixin into its own `html {}` block.
  - **Runtime verification:** The migration was tested on a copy of the real database, not the live one. The data was dumped into a throwaway `employee_verify` schema and the new backend run against it on port 8081. Checks:
    - V3 applied and Hibernate validation passed
    - Smoke tests passed: bad login → 401, USER POST → 403, USER reports → 403, refresh → 200, invalid phone → 400 with a field message, duplicate email → 409, new department created, monthly summary returned
    - The PDF was inspected visually
  - The throwaway schema was dropped afterwards.
- **Learning:**
  - Server-side sorting with `matSort` means binding a plain array, not `MatTableDataSource`, and turning `Sort` events into the API's `field,dir` parameter.
  - Idle tracking should register its listeners outside the Angular zone, so `mousemove` doesn't trigger change detection.
  - During the warning dialog, only its buttons should count as activity.
  - A FK on a natural key is a pragmatic way to add referential integrity to an existing schema without breaking the API.

### 9. Deployment readiness and hosting setup
- **Prompts:** "Is it ready to deploy as a webapp?" then "Go ahead, do the required changes for hosting."
- **AI output:**
  - Hardened the containers: the API runs as a non-root user with a health check; nginx adds security headers, gzip and asset caching.
  - Bound MySQL and the API to localhost, and moved `.env.example` next to `docker-compose.yml`, where compose actually reads it.
  - Added `docker-compose.prod.yml` with Caddy for automatic Let's Encrypt HTTPS.
  - Added `SeedAccountInitializer`, which sets the seeded accounts' passwords from `APP_ADMIN_PASSWORD` / `APP_READONLY_PASSWORD` and can disable the read-only user.
  - Added a GitHub Actions CI workflow and a README deployment guide.
- **Review/modification:**
  - Built the production images and ran them behind Caddy with a local HTTPS certificate. This end-to-end test found a real bug: logging in to a **disabled** account returned 500, because the controller only caught `BadCredentialsException`. It now catches `AuthenticationException` and returns the same 401 as a wrong password, so the response doesn't reveal which accounts exist. A unit test covers it.
  - An empty `ACME_EMAIL` would have produced an invalid Caddyfile, so the production overlay now requires it.
  - Configured passwords must be at least 10 characters, and startup fails otherwise.
- **Learning:** Container builds that succeed don't prove a deployment works; only running the real stack exercised the disabled-account path. Compose's `${VAR:?message}` makes missing production secrets fail fast with a readable error.

### 10. Free hosting: Vercel + Render + TiDB Cloud
- **Prompts:** "Can we host this on a platform completely free of cost?", then "Choose option 1" (Oracle Cloud), then "Cancel the hosting on Oracle, let's go for Vercel."
- **AI output:** Researched current free tiers. Vercel has no Java runtime or MySQL, so the AI proposed Vercel (frontend) + Render free Docker service (API) + TiDB Cloud Starter (MySQL-compatible database). It added:
  - `vercel.json`, with a `/api` rewrite to Render and the SPA fallback
  - `render.yaml`, a Render Blueprint
  - A login-page "waking up the server" state, and friendly 502/503/504 messages
  - A deployment guide
  - Removal of the Oracle guide and script, as requested
- **Review/modification:**
  - **TiDB tested locally** in Docker (v8.5.1) before committing to it. All Flyway migrations, Hibernate validation, CRUD, reports and exports worked, and the foreign key is enforced. One real difference surfaced: TiDB's default collation is case-sensitive, so "dept 1" created a second department next to "Dept 1". Department lookup is now case-insensitive in code (`findFirstByNameIgnoreCase`), so MySQL and TiDB behave the same.
  - **Render limits measured, not assumed:** the API ran in a container capped at 512 MB and 0.1 CPU. It used about 230 MB, so memory is fine, but startup took about 100 s. Lazy initialization was tried and rejected (no faster startup, slower first request). The login page therefore retries health checks for up to 3 minutes, because Vercel's proxy times out after 30 s.
- **Learning:** "MySQL-compatible" isn't identical; collation defaults alone changed behaviour. Free-tier CPU limits matter more than memory for JVM startup, so the UI has to handle cold starts explicitly.
- **Outcome:** Hosting was later cancelled before anything was deployed. `vercel.json`, `render.yaml` and the guide were removed. The case-insensitive department lookup and the login page's server-waking handling were kept, because they are correct on any host.

### 11. Bug sweep
- **Prompt:** "In this app clean all the bugs, problems."
- **AI output:** Reviewed the backend and frontend, probed the running API with curl, and fixed what it confirmed:
  - Unknown URLs, wrong HTTP methods and wrong content types returned **500**. They now return 404, 405 and 415.
  - A removed employee's email could never be reused ("already exists" for someone no longer listed). Migration V4 makes email unique among active employees only, using a generated column, with a rollback script.
  - Searching for `%` or `_` matched every record. Search text is now escaped, so it is matched literally.
  - A valid token for a deleted account could reach the controllers' error path. It is now a clean 401.
  - Frontend: quick filter changes could show results from an older request; each list now ignores out-of-date responses.
  - Frontend: an idle browser tab signed the user out of a tab they were using. Idle time is now shared across tabs, and signing out in one tab signs out the others.
  - Frontend: Excel/PDF downloads could be cancelled in Firefox/Safari because the file link was released immediately.
- **Review/modification:** Each backend bug was reproduced against the running API before fixing and re-checked afterwards on a copy of the database (V4 applied cleanly; normal search, duplicate detection and exports unchanged). 10 tests were added (64 in total, all passing).
- **Learning:** A catch-all exception handler hides Spring's own 4xx errors as 500s unless it checks for them. Soft deletes and unique constraints conflict unless the constraint only covers active rows.
