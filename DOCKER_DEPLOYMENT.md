# Docker deployment

This Compose setup retains the existing Eureka, six Spring Boot services, API Gateway, React SPA, and per-service MySQL schemas.

## Configure

1. Copy `.env.example` to `.env`.
2. Set unique `MYSQL_PASSWORD` and `MYSQL_ROOT_PASSWORD` values.
3. Keep `MYSQL_USER` equal to `DB_USERNAME`, and `MYSQL_PASSWORD` equal to `DB_PASSWORD`.
4. Generate one random `JWT_SECRET` of at least 32 bytes and use it for all services.
5. For email delivery, set `MAIL_HOST`, `MAIL_PORT`, `MAIL_USERNAME`, `MAIL_PASSWORD`, and `MAIL_FROM`. Gmail requires a Google App Password. Leave these unset to run without email delivery.
6. Set `FRONTEND_API_BASE_URL` to a URL the user's browser can reach for the Gateway. The default is `http://localhost:8086`; use the public host/domain for remote clients.

The example values are placeholders only. Do not commit `.env` or paste real credentials into source code.

## Start

```powershell
docker compose config
docker compose build
docker compose up -d
docker compose ps
docker compose logs -f
```

The database health check gates the database-backed services; Eureka health gates all discovery clients. Startup dependencies are not used as a replacement for Spring/Eureka retry behavior. The frontend is exposed on port 5173, Gateway on 8086, Eureka on 8761, and MySQL on host port `MYSQL_HOST_PORT` (3307 by default) mapped to container port 3306. The alternate host port avoids colliding with an existing local MySQL server; change it if 3307 is already in use.

Ensure host ports 8761, 8081-8086, 5173, and the configured MySQL host port are free before starting Compose. Stop any locally running TalentSync services normally, or change the published host ports in Compose; do not terminate processes unexpectedly.

## Verify

- Frontend: `http://localhost:5173`
- API Gateway health: `http://localhost:8086/actuator/health`
- Eureka dashboard: `http://localhost:8761`
- MySQL: `docker compose exec mysql mysqladmin ping -uroot -p`; from the host, connect to `localhost:MYSQL_HOST_PORT`.
- Service logs: `docker compose logs auth-service job-service application-service recruitment-service profile-service api-gateway`

Use the browser-facing API URL in `FRONTEND_API_BASE_URL`; Docker DNS names such as `api-gateway` are only resolvable inside the Compose network.

## Data safety and shutdown

MySQL data is stored in the named `mysql_data` volume and is retained by normal container recreation. This volume is separate from any MySQL installation already running on the host; existing local data is not deleted or imported automatically. Do not use `docker compose down -v` unless you explicitly intend to delete the Compose volume and its database contents. The initialization scripts create the five schemas and grant the configured application user access when the database volume is first initialized; changing them does not retroactively alter an existing volume.

Stop without deleting data using `docker compose down`. To restart services after changing configuration or code, use `docker compose up -d --build <service-name>`; restart the full stack with `docker compose up -d --build`.

## Troubleshooting

- `docker compose` cannot connect: start Docker Desktop/Engine and retry `docker info`.
- Database users cannot access a schema: check the matching `MYSQL_USER`/`DB_USERNAME` and password values; the init grant runs only for a newly initialized volume.
- Services cannot discover peers: inspect Eureka logs and confirm Compose uses `EUREKA_URL=http://eureka-server:8761/eureka/`.
- Frontend API requests fail in the browser: confirm `FRONTEND_API_BASE_URL` is browser-reachable and the browser origin is included in the four Gateway `CORS_ALLOWED_ORIGIN_*` values.
- JWT validation fails: ensure all services use the exact same `JWT_SECRET`; do not log or publish it.
