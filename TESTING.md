# Testing TalentSync

## Requirements

- Java 17 and Maven 3.9+
- Node.js 20+ and npm (CI and container builds use Node.js 24)
- Docker Engine is only required for Compose/image verification; the service unit/API tests use isolated H2 databases.

## Backend tests

Each Maven service is an independent project. Run the tests from the repository root:

```powershell
$modules = @("EurekaServer1", "AuthService1", "JobService1", "ApplicationService1", "RecruitmentService1", "ProfileService1", "ApiGateway1")
foreach ($module in $modules) {
    mvn.cmd -f "$module\pom.xml" clean test
    if ($LASTEXITCODE -ne 0) { throw "Tests failed for $module" }
}
```

In a Unix shell, run `mvn -f <module>/pom.xml clean test` for each of the seven module folders. These tests do not connect to or reset the local MySQL databases.

## Frontend build

```powershell
npm.cmd --prefix frontend ci
npm.cmd --prefix frontend run build
```

## Compose validation

Copy `.env.example` to `.env`, replace every placeholder with private local values, then run:

```powershell
docker compose config --quiet
docker compose build
```

`docker compose config --quiet` parses the configuration without starting Docker Engine. `docker compose build` validates image build steps and requires a running Docker Engine.

## Runtime checks

When Compose is running, verify service health with `docker compose ps`, inspect startup errors with `docker compose logs`, check Eureka at `http://localhost:8761`, and call the Gateway at `http://localhost:8086`. The frontend runs at `http://localhost:5173`. Swagger is available directly on the applicable backend service ports at `/swagger-ui/index.html`.

The automated Maven tests are not a substitute for live end-to-end verification against MySQL, SMTP, Eureka, and the Gateway. Record those runtime checks separately; do not infer container health from a successful image build.
