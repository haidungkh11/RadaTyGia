# Technical decisions

| Topic | Status | Decision / proposal | Still to confirm |
|---|---|---|---|
| Application shape | Proposed (ADR-0001) | Modular monolith | Revisit only if independent deployment is needed |
| Frontend | **Confirmed** (ADR-0002) | Angular 21, standalone, feature-oriented, Vitest, ESLint | — |
| Backend | **Confirmed** (ADR-0002) | Java 17, Spring Boot 4.1.3, Maven wrapper, package `vn.radartygia` | — |
| Database migrations | **Confirmed** | Flyway, `ddl-auto=validate` | — |
| Database | **Confirmed** | PostgreSQL `postgres:18.1-alpine` | Managed vs. self-hosted in production |
| FX data | Open | Provider adapter interface + fixtures | Actual licensed provider(s) |
| Rate type | Open | Indicative/reference | Bid/ask/mid/buy/sell semantics |
| Precision | Proposed | BigDecimal + PostgreSQL NUMERIC, decimal strings in JSON | Required precision/scale |
| Timestamp | Proposed | TIMESTAMPTZ UTC, injected `Clock` | Provider timestamp semantics |
| Error format | **Confirmed** (base) | RFC 9457 Problem Details + `code` + `correlationId` | — |
| Auth | **Confirmed** (ADR-0003) | JWT access + rotating refresh cookie, roles TSC/CN/KH, Spring Security resource server | Rate limiting, email verification, MFA |
| API docs | **Confirmed** | springdoc-openapi 3.1.1, Swagger UI `/swagger-ui.html` | Exposure in production |
| Alerts | Open | In-app rules first | Channels and delivery guarantees |
| Charts | **Confirmed** (ADR-0007) | Chart.js 4.6.2 (MIT), lazy-loaded; dashboard daily charts for cost price + gap curve | Licence re-check before any major upgrade; ApexCharts ≥ 4 needs a commercial licence |
| Deployment | **Confirmed** (initial) | Docker Compose: postgres + backend + nginx frontend | Production host, TLS, secrets |

Do not fill unknowns with made-up details. Capture approved decisions in ADRs and update this table.
