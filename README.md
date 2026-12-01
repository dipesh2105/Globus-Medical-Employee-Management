# Globus Medical – Employee Management

A full-stack web app for managing an organisation's employee directory, built with **Angular 19**, **Spring Boot 3** and **MySQL**.

- **Authentication:** JWT login with BCrypt-hashed passwords, a 30-minute idle timeout with a warning, and automatic token refresh.
- **Roles:** admins get full access; read-only users can only browse the directory.
- **Employees:** a Material data table with server-side pagination, column sorting and debounced search. Admins add, edit and delete records through a form validated on both client and server (email, phone, duplicates), with confirmation dialogs and toast notifications.
- **Reports:** summary cards, breakdowns by status, department and month, a date-range filter, and Excel and PDF export of the filtered data.
- **Database:** Flyway-managed migrations with primary-key, foreign-key, unique and check constraints, and soft deletes.
- **Quality:** 54 automated tests (39 backend, 15 frontend), Swagger API docs, and an [AI usage log](AI_USAGE_LOG.md).

## Repository layout

| Path | Contents |
|---|---|
| [`Application/backend`](Application/backend) | Spring Boot REST API |
| [`Application/frontend`](Application/frontend) | Angular SPA |
| [`Application/docker-compose.yml`](Application/docker-compose.yml) | MySQL, API and frontend containers |
| [`api-test-collections`](api-test-collections) | PowerShell scripts that call each API endpoint |
| [`AI_USAGE_LOG.md`](AI_USAGE_LOG.md) | AI tools, prompts, and how their output was reviewed |

**Setup, demo accounts, schema and the full API reference are in [Application/README.md](Application/README.md).** For free hosting (Vercel + Render + TiDB Cloud), see [Application/deploy/VERCEL_RENDER_TIDB.md](Application/deploy/VERCEL_RENDER_TIDB.md).
