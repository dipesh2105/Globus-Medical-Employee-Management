# Globus Medical — Employee Management

Full-stack employee directory with JWT login, role-based access, employee CRUD, and a filterable report with Excel/PDF export.

| Layer | Technology |
|---|---|
| Frontend | Angular 19 (standalone components, Reactive Forms, Angular Material) — `frontend/` |
| Backend | Spring Boot 3.4, Spring Security (JWT), Spring Data JPA, Flyway — `backend/` |
| Database | MySQL 8.4 (Docker, host port 3307) |
| Exports | Apache POI (.xlsx), Apache PDFBox (.pdf) |

```
Angular (4200) ──/api proxy──▶ Spring Boot (8080) ──JPA──▶ MySQL (3307 → 3306)
```

## Prerequisites

- Java 17+ and Maven 3.9+
- Node.js 20+ and npm
- Docker Desktop (for MySQL)

## Setup

### 1. Configure environment

For Docker Compose, copy `Application/.env.example` to `Application/.env` and set real values. When running the API directly with Maven, set these variables in your shell:

| Variable | Example | Purpose |
|---|---|---|
| `SPRING_DATASOURCE_URL` | `jdbc:mysql://127.0.0.1:3307/employee_db?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC` | MySQL JDBC URL |
| `SPRING_DATASOURCE_USERNAME` | `employee` | Database user |
| `SPRING_DATASOURCE_PASSWORD` | — | Database password |
| `JWT_SECRET` | 32+ random characters | HMAC signing key (startup fails if shorter than 32 bytes) |
| `JWT_EXPIRATION_MS` | `3600000` | Token lifetime (default 1 hour) |
| `CORS_ALLOWED_ORIGINS` | `http://localhost:4200` | Comma-separated browser origins |

### 2. Start MySQL

```powershell
docker compose up -d employee-mysql
```

### 3. Start the API

On Windows, `powershell -ExecutionPolicy Bypass -File backend\start-local.ps1` starts the built jar with the settings from `Application/.env`. It runs from a copy of the jar, so rebuilding never breaks the running server. Or use Maven directly:

```powershell
cd backend
mvn test            # unit + web-layer tests
mvn spring-boot:run # http://localhost:8080
```

Flyway creates and migrates the schema on startup; Hibernate then validates it (`ddl-auto=validate`).

### 4. Start the frontend

```powershell
cd frontend
npm install
npm start           # ng serve on http://localhost:4200, proxies /api to :8080
npm test -- --watch=false --browsers=ChromeHeadless
```

Alternatively, `docker compose up -d --build` runs all three services.

## Deployment

The stack is three containers: MySQL, the API (non-root, with a health check), and nginx. nginx serves the built Angular app and proxies `/api` to the API, so the browser only ever talks to one origin. For production, [`docker-compose.prod.yml`](docker-compose.prod.yml) adds **Caddy**, which gets and renews a Let's Encrypt HTTPS certificate automatically. Only Caddy is reachable from outside (ports 80 and 443); MySQL, the API and nginx stay on the private Docker network.

### Production server (any Linux VM with Docker)

1. Point a DNS record (for example `employees.yourdomain.com`) at the server's public IP, and open ports 80 and 443.
2. On the server:
   ```bash
   git clone https://github.com/dipesh2105/Globus-Medical-Employee-Management.git
   cd Globus-Medical-Employee-Management/Application
   cp .env.example .env
   nano .env    # set MYSQL_*, JWT_SECRET, APP_ADMIN_PASSWORD, DOMAIN, ACME_EMAIL
   docker compose -f docker-compose.yml -f docker-compose.prod.yml up -d --build
   ```
3. Open `https://<DOMAIN>` and sign in as `av.chen` with your `APP_ADMIN_PASSWORD`.

Startup stops with a clear error if `DOMAIN`, `ACME_EMAIL`, `JWT_SECRET` or `APP_ADMIN_PASSWORD` is missing.

**Seeded accounts:** `APP_ADMIN_PASSWORD` and `APP_READONLY_PASSWORD` (10+ characters) replace the demo password at startup, and `APP_READONLY_ENABLED=false` turns off the read-only account. These values are re-applied on every start, so `.env` is the single place to change them. The API logs a warning while any enabled account still uses `password123`.

**Updating:** `git pull` and then rerun the same `docker compose … up -d --build` command. Flyway applies any new migrations on startup.

**Backups:** the data lives in the `employee-mysql-data` volume. A nightly dump is enough for this app:
```bash
docker exec employee-management-mysql sh -c 'mysqldump -uroot -p"$MYSQL_ROOT_PASSWORD" "$MYSQL_DATABASE"' > backup-$(date +%F).sql
```

### Continuous integration

[`.github/workflows/ci.yml`](../.github/workflows/ci.yml) runs on every push and pull request: backend tests, frontend tests and production build, then both Docker image builds.

## Demo accounts

Both are seeded by Flyway with BCrypt-hashed passwords. On a hosted instance, set `APP_ADMIN_PASSWORD` / `APP_READONLY_PASSWORD` (see Deployment).

| Username | Password | Role | Access |
|---|---|---|---|
| `av.chen` | `password123` | `ADMIN` | Employees (create/edit/delete) and Reports |
| `j.doe` | `password123` | `USER` | Employees, read-only. Reports menu hidden, API returns 403 |

## Features by use case

| Use case | Implementation |
|---|---|
| UC-LOGIN-01/02 | Reactive form (username ≥ 3, password ≥ 6, submit disabled until valid); token stored in `localStorage`; API error shown inline |
| UC-LOGIN-03 | "Remember my username" checkbox; sliding-session **token refresh** via `POST /api/auth/refresh` when an active user's token has < 10 min left |
| UC-LOGIN-04 | 30-minute idle timeout with a **60-second countdown warning dialog** ("Stay signed in" / "Sign out") |
| UC-TXN-01 | `mat-table` with server-side pagination (10/page), `matSort` column sorting (asc/desc), search and filters |
| UC-TXN-02/03/04 | Material dialog with pre-filled reactive form (click a row or ✎ to edit); confirmation dialog before (soft) delete; success/error toasts; table refreshes |
| UC-TXN-05 | Client: required, not-blank, email, custom phone validator. Server: Bean Validation incl. `@Pattern` on phone; duplicate email → 409, shown on the email field |
| UC-TXN-06 | Search debounced 300 ms; "Clear filters" button |
| UC-RPT-01/05 | Read-only sortable `mat-table`; Material date-range picker defaulting to the current month (with This month / This year / All time presets), validated from ≤ to on both client and server |
| UC-RPT-02/03 | Exports all filtered rows. Excel: bold, frozen, auto-filtered headers. PDF: company header, title, generation timestamp, filter summary, gridded table, page numbers |
| UC-RPT-04 | Summary cards (total, by status), by-department breakdown, and **by-month** aggregation (`GROUP BY year, month`) |
| UC-LOGOUT-01/02 | Logout clears the token; `authGuard` on all routes except `/login` rejects missing **or expired** tokens; any 401 from the API signs the user out |
| Role-based menu | Reports link and admin actions shown only to `ADMIN`; enforced server-side by Spring Security and client-side by `adminGuard` |
| Live data | Employees and Reports re-read the API every 15 s while the tab is visible (and immediately on returning to it), so changes from other users or made directly in MySQL appear without a reload; a manual Refresh button and "updated" time are shown |

## Database schema

Managed by Flyway (`backend/src/main/resources/db/migration`, rollbacks in `db/rollback`).

| Table | Key constraints |
|---|---|
| `departments` | PK `name` |
| `employees` | PK `id`; email UNIQUE among active (not removed) employees, via generated column `active_email`; NOT NULL name/department/email/status; CHECK status ∈ (ACTIVE, ON_LEAVE, INACTIVE); **FK `department` → `departments.name`**; indexes on department, status, created_at, deleted_at |
| `users` | PK `username`; BCrypt `password_hash`; CHECK role ∈ (ADMIN, USER) |

Employees are soft-deleted (`deleted_at`) and excluded from all reads and reports. New departments typed in the employee form are created automatically so the FK always holds.

## API

All routes except `/api/auth/login` and `/api/health` require `Authorization: Bearer <token>`. Interactive docs: Swagger UI at `/swagger-ui.html` (OpenAPI JSON at `/v3/api-docs`), which also needs a token.

| Method | Path | Role | Description |
|---|---|---|---|
| POST | `/api/auth/login` | public | `{username, password}` → `{token, expiresAt}`; 401 on bad credentials |
| POST | `/api/auth/refresh` | any | Returns a fresh token for a still-valid one |
| GET | `/api/health` | public | `{status: "UP"}` |
| GET | `/api/employees` | ADMIN, USER | Query: `page`, `size` (≤100), `sort=field,asc|desc` (name, department, email, status, createdAt, id), `search`, `department`, `status` |
| POST | `/api/employees` | ADMIN | Create; 400 on validation, 409 on duplicate email |
| PUT | `/api/employees/{id}` | ADMIN | Update; 404 if missing/deleted |
| DELETE | `/api/employees/{id}` | ADMIN | Soft delete |
| GET | `/api/departments` | ADMIN, USER | Department names, sorted |
| GET | `/api/reports/employees` | ADMIN | Employee filters plus `fromDate`/`toDate` (`yyyy-MM-dd`, created date, inclusive) |
| GET | `/api/reports/summary` | ADMIN | `{total, byStatus, byDepartment, byMonth}` for the date range |
| GET | `/api/reports/employees/export/excel` | ADMIN | `.xlsx` of all filtered rows |
| GET | `/api/reports/employees/export/pdf` | ADMIN | `.pdf` of all filtered rows |

Statuses are `Active`, `On Leave`, `Inactive` (enum names such as `ON_LEAVE` are also accepted). Phone numbers are optional; when given they must be exactly 10 digits (spaces, dashes and parentheses are allowed while typing) and are stored as plain digits, e.g. `5550100101`.

Errors share one envelope:

```json
{ "error": { "code": "VALIDATION_FAILED", "message": "Request validation failed", "details": { "phone": "..." } } }
```

Codes: `INVALID_CREDENTIALS`, `UNAUTHORIZED` (401), `FORBIDDEN` (403), `VALIDATION_FAILED` / `BAD_REQUEST` / `INVALID_DATE_RANGE` (400), `EMPLOYEE_NOT_FOUND` (404), `EMAIL_EXISTS` / `CONFLICT` (409).

## Security notes

- Passwords are BCrypt-hashed; JWTs are HMAC-SHA signed and stateless. Logout discards the token client-side (there is no server-side denylist), and tokens expire after `JWT_EXPIRATION_MS`.
- All queries go through Spring Data / the Criteria API with bound parameters, so there is no string-built SQL. Sort fields are whitelisted.
- Input is validated on both client and server; the server is authoritative.

## Tests

- **Backend (`mvn test`, 46 tests):** JWT issuing and secret checks; login failure handling (including disabled accounts); seeded-account password configuration; employee service (trimming, duplicate email, soft delete, department FK handling); request validation (phone and email); PDF/Excel content (title, date, filters, pagination); role authorization with MockMvc (401/403/200 per role); 404/405/415 error mapping; tokens for deleted accounts; literal `%`/`_` in search.
- **Frontend (`npm test`, 22 tests):** custom validators; live auto-refresh and report date presets; auth service token expiry and role parsing; `authGuard`/`adminGuard`; interceptor bearer header and 401 → sign-out; idle sign-out shared across browser tabs.
