# Docker deployment plan

## Initial topology
Use Docker Compose with:
- Angular frontend container.
- Spring Boot backend container.
- PostgreSQL container with a named persistent volume.

Keep PostgreSQL on a private Compose network. Only publish the frontend/reverse-proxy port(s) required by the environment.

## Development versus production
Development:
- Local `.env` file ignored by Git.
- Optional local database port binding to `127.0.0.1`.
- Hot reload/dev server may be used separately from production image.
- Seed data must be synthetic and clearly marked.

Production:
- HTTPS termination and secure headers.
- Secrets injected by platform secret management.
- Non-root containers, pinned image versions, minimal runtime images.
- Health/readiness checks and restart policy.
- Resource limits and log rotation.
- Persistent volume plus tested backup/restore.
- Database not publicly exposed.
- Restricted admin access and MFA where available.
- Separate configuration from development.
- Migration execution controlled and observable.

## Compose safety
Before running:
1. Inspect the Compose file and Dockerfiles.
2. Run `docker compose config`.
3. Confirm project name, volumes, ports, networks, and environment variables.
4. Never use `docker compose down -v` unless the user explicitly confirms volume deletion.
5. Never deploy or modify a production host without explicit authorization.

## Release checklist
- Images built reproducibly and tagged immutably.
- No secrets embedded in image layers.
- Database volume and backup procedure verified.
- Migrations tested on a representative database.
- Provider egress, timeout, quota, and failure behavior tested.
- Health checks and logs verified.
- TLS, CORS, auth, rate limits, and admin access verified.
- Rollback/forward-fix procedure documented.
