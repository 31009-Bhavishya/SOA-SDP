# Runtime Validation Report

**Generated:** 2026-11-29T02:27:28+05:30  
**Target:** `E:\downloads\TalentSync-Microservices-Renamed\TalentSync-Microservices`

## Summary

| Step | Status | Exit code | Details |
|---|---|---:|---|
| Maven tests | PASS | 0 for each module | Seven modules; 26 tests passed, 0 failures, 0 errors, 0 skipped |
| Frontend production build | PASS | 0 | `npm.cmd --prefix frontend run build` |
| Compose configuration | PASS | 0 | `docker compose --env-file .env.example config --quiet` |
| Browser smoke check | PARTIAL | N/A | Existing app UI search/results and job details were exercised; not a standalone automated suite |
| Docker image build/startup | BLOCKED | N/A | Docker CLI is installed, but Docker Engine is unavailable |
| Modified-stack startup | UNVERIFIED | N/A | Existing local services were not restarted; the latest source changes were not verified in a fresh deployment |

**Overall:** PARTIAL — Maven tests, frontend build, and Compose configuration passed. Container build and deployment could not be verified because Docker Engine was not running.

## Environment and validation tiers

- **Docker:** UNAVAILABLE — `docker info` could not connect to `npipe:////./pipe/dockerDesktopLinuxEngine`.
- **Node.js:** AVAILABLE — v24.11.1.
- **Playwright browser download:** UNAVAILABLE — `npx.cmd --yes playwright install --with-deps chromium` encountered `read ECONNRESET` while downloading Chrome for Testing; the retry was stopped.
- **Browser tier:** Integrated browser smoke checks were performed against the already-running frontend. This does not replace a repeatable Playwright test suite.
- **Infrastructure tier:** Docker-based infrastructure could not run. Maven tests ran independently; no production database was reset or modified.

## Test evidence

### Maven modules

All commands were `mvn test`; each exited 0.

| Module | Passed | Failed | Errors | Skipped |
|---|---:|---:|---:|---:|
| AuthService1 | 3 | 0 | 0 | 0 |
| JobService1 | 8 | 0 | 0 | 0 |
| ApplicationService1 | 3 | 0 | 0 | 0 |
| RecruitmentService1 | 4 | 0 | 0 | 0 |
| ProfileService1 | 4 | 0 | 0 | 0 |
| EurekaServer1 | 1 | 0 | 0 | 0 |
| ApiGateway1 | 3 | 0 | 0 | 0 |
| **Total** | **26** | **0** | **0** | **0** |

### Frontend

`npm.cmd --prefix frontend run build` exited 0. The Vite production build completed successfully.

### Compose

`docker compose --env-file .env.example config --quiet` exited 0. This validates Compose syntax and variable interpolation only; it does not verify image builds, health checks, service discovery, or live routes.

### Browser smoke checks

The already-running frontend was inspected in a browser. Java job search results appeared, a job details view opened, and the browser was returned to the browse page. This was a manual smoke check, not an automated end-to-end test of authentication, publishing, applications, or interview scheduling.

## Deployment blockers and remaining verification

1. Start Docker Desktop / Docker Engine, then rerun image builds and container health checks.
2. Verify service registration, Swagger, Gateway routes, authentication, and business flows against the Compose deployment.
3. Restart the existing Gateway normally before expecting the new CORS configuration to affect port 8086. Existing local processes were left running.
4. Add and run a persistent browser E2E suite after browser tooling is available.

No containers were built or started. No existing database records were deleted or reset.
