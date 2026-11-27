# Radar Tỷ Giá — Claude Code project kit

This repository kit is tailored for a public FX monitoring application using Angular, Java Spring Boot, PostgreSQL, and Docker Compose.

## Confirmed product direction
- Audience: public Internet users.
- Data: external FX provider(s), provider not selected yet.
- Features: dashboard, bảng giá vốn (cost prices), user & permission admin, audit log. (Rate history and alerts were removed 2026-11-25.)
- Deployment: Docker.
- Architecture: modular monolith.

## Repository layout
```
backend/          Spring Boot 4.1.3 (Java 17, Maven wrapper)      → ./mvnw verify
frontend/         Angular 21 SPA (served by nginx in Docker)      → npm run lint | ng test | build
infra/docker/     compose.yaml (full stack), compose.dev.yaml (DB on 127.0.0.1:5433)
docs/             product, architecture, API, security, ADRs
.claude/          rules and skills for Claude Code
.env.example      placeholders for Compose; copy to .env (git-ignored)
```
Local dev: Postgres `docker compose -f infra/docker/compose.yaml -f infra/docker/compose.dev.yaml --env-file .env up -d postgres` (127.0.0.1:5433) → backend `SPRING_PROFILES_ACTIVE=local ./mvnw spring-boot:run` (:8090, Swagger `/swagger-ui.html`) → frontend `npm start` (:4200, login screen).

Quick start (full stack): `cp .env.example .env` (set `APP_JWT_SECRET`, `ADMIN_*`) → `docker compose -f infra/docker/compose.yaml --env-file .env up -d --build` → http://127.0.0.1:8081. See `CLAUDE.md` → Commands for details.

## Install
1. Extract the kit into the root of your application repository.
2. Keep `CLAUDE.md`, `.claude/`, `docs/`, and `.gitignore` at the repository root.
3. If the repository already has `.gitignore`, merge entries rather than replacing it.
4. Open Claude Code from the repository root.
5. Ask Claude to inspect and plan before generating application code.

## Skills
- `/plan-feature`
- `/implement-feature`
- `/api-contract`
- `/db-migration`
- `/integrate-provider`
- `/code-review`
- `/release-check`

## Suggested first Claude Code prompt
Read `CLAUDE.md`, all relevant `.claude/rules/`, and all files in `docs/`. Inspect the repository and git status without modifying anything. Then produce a phased implementation plan for the public MVP: public dashboard, historical rates, user alerts, and admin console. Identify unresolved provider, licensing, rate semantics, authentication, freshness, and deployment decisions. Do not generate application code or migrations until I approve the plan.

## Important
The provider has not been selected. Do not invent provider endpoints, credentials, real market data, licensing rights, or quote semantics. The API example values in documentation are illustrative only. Confirm the provider contract and legal display/redistribution rights before publishing rates publicly.
