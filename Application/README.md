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

Copy `.env.example` (repository root) to `.env` and set real values. The backend reads these variables:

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

## Demo accounts

Both are seeded by Flyway with BCrypt-hashed passwords. **Change them before any shared deployment.**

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
| UC-RPT-01/05 | Read-only sortable `mat-table`; Material date-range picker defaulting to the current month, validated from ≤ to on both client and server |
| UC-RPT-02/03 | Exports all filtered rows. Excel: bold, frozen, auto-filtered headers. PDF: company header, title, generation timestamp, filter summary, gridded table, page numbers |
| UC-RPT-04 | Summary cards (total, by status), by-department breakdown, and **by-month** aggregation (`GROUP BY year, month`) |
| UC-LOGOUT-01/02 | Logout clears the token; `authGuard` on all routes except `/login` rejects missing **or expired** tokens; any 401 from the API signs the user out |
| Role-based menu | Reports link and admin actions shown only to `ADMIN`; enforced server-side by Spring Security and client-side by `adminGuard` |

## Database schema

Managed by Flyway (`backend/src/main/resources/db/migration`, rollbacks in `db/rollback`).

| Table | Key constraints |
|---|---|
| `departments` | PK `name` |
| `employees` | PK `id`; UNIQUE `email`; NOT NULL name/department/email/status; CHECK status ∈ (ACTIVE, ON_LEAVE, INACTIVE); **FK `department` → `departments.name`**; indexes on department, status, created_at, deleted_at |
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

Statuses are `Active`, `On Leave`, `Inactive` (enum names such as `ON_LEAVE` are also accepted). Phone numbers are optional; when given they must contain 7–15 digits, with only `+`, spaces, dashes and parentheses.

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

- **Backend (`mvn test`, 33 tests):** JWT issuing and secret checks; employee service (trimming, duplicate email, soft delete, department FK handling); request validation (phone and email); PDF/Excel content (title, date, filters, pagination); role authorization with MockMvc (401/403/200 per role).
- **Frontend (`npm test`, 15 tests):** custom validators; auth service token expiry and role parsing; `authGuard`/`adminGuard`; interceptor bearer header and 401 → sign-out.
