# TalentSync – Microservices Recruitment Platform

TalentSync is an existing Spring Boot microservices application with a React/Vite frontend. Each service retains its own database and the API Gateway remains the browser-facing API.

## Services and ports

| Component | Folder | Port |
|---|---|---:|
| Eureka discovery | `EurekaServer1` | 8761 |
| Authentication | `AuthService1` | 8081 |
| Jobs | `JobService1` | 8082 |
| Applications | `ApplicationService1` | 8083 |
| Recruitment and interviews | `RecruitmentService1` | 8084 |
| Profiles | `ProfileService1` | 8085 |
| API Gateway | `ApiGateway1` | 8086 |
| React frontend | `frontend` | 5173 |

Requirements: Java 17+, Maven 3.9+, Node.js 20+, and MySQL 8+.

## Database and environment

Create these schemas once, or run `database/init.sql`:

```sql
CREATE DATABASE IF NOT EXISTS talentsync_auth;
CREATE DATABASE IF NOT EXISTS talentsync_jobs;
CREATE DATABASE IF NOT EXISTS talentsync_applications;
CREATE DATABASE IF NOT EXISTS talentsync_recruitment;
CREATE DATABASE IF NOT EXISTS talentsync_profiles;
```

Set `DB_USERNAME` and `DB_PASSWORD` in the environment used to launch the database-backed services. They have no source-code password defaults. Set one shared `JWT_SECRET` of at least 32 bytes for AuthService and all four protected data services. For example, in PowerShell:

```powershell
$env:DB_USERNAME = "root"
$env:DB_PASSWORD = "<your-local-mysql-password>"
$bytes = New-Object byte[] 48
[Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($bytes)
$env:JWT_SECRET = [Convert]::ToBase64String($bytes)
```

Keep the generated secret private and use the same value for every service process. Do not commit credentials. If starting services separately, set the variables in each service terminal. `start-services-windows.bat` checks that all three variables are present and passes them to its child processes.

RecruitmentService sends interview notifications through SMTP. Set `MAIL_HOST`, `MAIL_PORT`, `MAIL_USERNAME`, `MAIL_PASSWORD`, and `MAIL_FROM` in the environment used to launch that service. `MAIL_SMTP_AUTH` and `MAIL_SMTP_STARTTLS_ENABLE` default to `true`; SMTP connection/read/write timeouts default to five seconds. If SMTP is not configured or delivery fails, the interview remains saved and the API/UI reports the email as failed.

For Gmail, use `smtp.gmail.com` on port `587`, enable 2-Step Verification on the account, and create a Google App Password. Set `MAIL_USERNAME` and `MAIL_FROM` to the Gmail account and `MAIL_PASSWORD` to that App Password. Never put the real App Password in `.env.example`, source control, or source code. The example file contains placeholders only and is not automatically loaded by Spring Boot.

PowerShell example (replace placeholders locally; keep the App Password private):

```powershell
$env:MAIL_HOST = "smtp.gmail.com"
$env:MAIL_PORT = "587"
$env:MAIL_USERNAME = "your-account@gmail.com"
$env:MAIL_PASSWORD = "<your-Google-App-Password>"
$env:MAIL_FROM = "your-account@gmail.com"
$env:MAIL_SMTP_AUTH = "true"
$env:MAIL_SMTP_STARTTLS_ENABLE = "true"
.\start-services-windows.bat
```

Set these variables before starting RecruitmentService1 when launching services individually. The API response includes `notificationStatus` (`SENT`, `FAILED`, or `NOT_SENT_DUPLICATE`) so the frontend can report actual delivery status.

JPA uses `ddl-auto: update` to evolve the current schema without dropping tables. JobService seeds 30 fictional, clearly marked sample jobs on startup. The seed checks title/company before inserting, so repeated restarts do not create duplicates or overwrite existing jobs.

## Start services

Start MySQL, then launch the project from a terminal where the environment above is set:

```cmd
start-services-windows.bat
```

Alternatively, start each module in its own terminal using `mvn.cmd spring-boot:run` from that module's directory, in this order:

1. `EurekaServer1`
2. `AuthService1`, `JobService1`, `ApplicationService1`, `RecruitmentService1`, `ProfileService1`
3. `ApiGateway1`
4. `frontend` with `npm.cmd run dev`

The frontend uses `http://localhost:8086` by default. Override the gateway URL with `VITE_API_BASE_URL` when needed. Eureka dashboard: `http://localhost:8761`. Service health: `http://localhost:<port>/actuator/health`.

## API through the gateway

Authentication:

- `POST /api/auth/register` — create a candidate or recruiter account.
- `POST /api/auth/login` — verify the BCrypt password and return a 12-hour JWT.

Jobs (public reads; recruiter JWT required for management):

- `GET /api/jobs` — optional `q`, `title`, `company`, `location`, `category`, `experienceLevel`, `employmentType`, `workMode`, and `sort` (`newest`, `salarydesc`, or `salaryasc`) query parameters.
- `GET /api/jobs/{id}` and `GET /api/jobs/mine`
- `POST /api/jobs`, `PUT /api/jobs/{id}`, `DELETE /api/jobs/{id}`

Applications (candidate/recruiter JWT required):

- `POST /api/applications` — candidate applies with `jobId`, optional `coverNote` and `resumeUrl`.
- `GET /api/applications/mine`
- `GET /api/applications/job/{jobId}` and `GET /api/applications/applicant/{email}` — recruiter sees applications to their own jobs.
- `GET /api/applications/{id}`, `PATCH /api/applications/{id}/status`, `DELETE /api/applications/{id}` — the candidate may withdraw while an application is Applied/Under Review; the owning recruiter may update status.

Profiles:

- `GET /api/profiles/me`, `PUT /api/profiles/me` — view and update the signed-in candidate's profile.
- `GET /api/profiles/{email}` — a candidate can view their own profile; a recruiter can view it only when that candidate applied to one of their jobs.

Recruitment and interviews (recruiter JWT required):

- `GET /api/recruitment`, `GET /api/recruitment/{id}`
- `GET /api/recruitment/mine` — candidate's own scheduled interviews.
- `POST /api/recruitment` — schedule an interview for an application owned by the recruiter.
- `PUT /api/recruitment/{id}/interview` — reschedule.
- `PATCH /api/recruitment/{id}/stage` and `PATCH /api/recruitment/{id}/interview-status`

All protected requests use `Authorization: Bearer <JWT>`. ApplicationService resolves a job through Eureka before accepting an application; RecruitmentService verifies application ownership and synchronizes application status. `resumeUrl` is a link field only: this project does not include file storage or binary resume upload.

## Frontend

The React client is served by Vite on port 5173 and calls the API Gateway. It supports job search and filters, job details, account registration and login, candidate application/profile flows, recruiter job management, applicant review/status updates, and interview scheduling. The UI stores the short-lived JWT in tab-scoped session storage.

## Build and tests

Run `mvn test` from each service folder. Run `npm run build` from `frontend`. The service tests use an isolated H2 database and do not require resetting the MySQL schemas.

## Docker deployment

The root `docker-compose.yml` runs MySQL, Eureka, all six Spring Boot services, the Gateway, and the production React frontend. Copy `.env.example` to `.env`, replace the placeholder values (especially the database passwords and shared `JWT_SECRET`), then run:

```powershell
docker compose config
docker compose build
docker compose up -d
docker compose ps
```

The MySQL data is kept in the named `mysql_data` volume. Do not use `docker compose down -v` unless you intend to delete that data. See [DOCKER_DEPLOYMENT.md](./DOCKER_DEPLOYMENT.md) for configuration, verification, restart, and troubleshooting details, and [TESTING.md](./TESTING.md) for the full backend/frontend test commands.

GitHub Actions runs each Maven module's tests, builds the frontend, validates Compose, and builds container images without publishing them.
