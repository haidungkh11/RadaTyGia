# ADR-0002: Stack versions for the base projects

- Status: Accepted
- Date: 2026-11-25

## Context
The repository had no code. Base frontend and backend projects were needed. The development machine has JDK 11 and 17, Node 22.12, Angular CLI 21, and Docker; it has no global Maven.

## Options considered
- Spring Boot 3.5.x: the user's initial choice, but it is out of OSS support and no longer offered by Spring Initializr.
- Spring Boot 4.2.0: newest release, with no patch releases yet.
- Spring Boot 4.1.3: a patched 4.x line that supports Java 17.

## Decision
- Backend: Java 17, Spring Boot 4.1.3, Maven Wrapper, package `vn.radartygia`, Flyway, PostgreSQL driver, Testcontainers.
- Frontend: Angular 21 (standalone, zoneless), strict TypeScript, SCSS, Vitest, angular-eslint.
- Database image: `postgres:18.1-alpine`, used by both Compose and Testcontainers.

## Consequences
- Spring Boot 4 brings Spring Framework 7, Jakarta EE 11 and Jackson 3; code samples written for Boot 3 may need adapting.
- Java 17 is the minimum for Boot 4. Moving to Java 21+ is possible later with approval.
- Version upgrades require user approval and an update to this ADR or a new one.
