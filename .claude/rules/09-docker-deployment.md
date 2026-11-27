---
paths:
  - "infra/docker/**"
  - "**/Dockerfile"
  - "**/compose*.yaml"
  - "**/compose*.yml"
---

# Docker and deployment rules

- Use Docker Compose for local development and the initial simple deployment topology.
- Pin image versions; avoid `latest` for reproducible deployments.
- Use multi-stage builds and non-root runtime users where practical.
- Keep secrets out of Dockerfiles, image layers, build args, Compose committed files, and frontend bundles.
- Provide `.env.example` with placeholders only; ignore actual `.env` files.
- Bind database ports to localhost for local development unless external access is explicitly required.
- Do not publish PostgreSQL publicly. Backend should reach it over the private Compose network.
- Define healthchecks and dependency readiness; `depends_on` alone does not prove an application is ready.
- Persist PostgreSQL data in a named volume and document backup/restore. Never delete volumes casually.
- Separate development and production Compose configuration. Production needs TLS termination, secret management, backups, resource limits, logging/rotation, and restricted network exposure.
- Run `docker compose config` and inspect the rendered configuration before applying changes.
- Never run destructive Compose commands such as `down -v` without explicit confirmation.
