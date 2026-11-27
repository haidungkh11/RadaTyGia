# Architecture rules

- Prefer a modular monolith until measured scaling, team ownership, or deployment constraints justify service extraction.
- Define module ownership and dependencies explicitly. Avoid cyclic dependencies.
- Keep domain logic independent of Spring, Angular, JPA, HTTP clients, and provider SDKs where practical.
- Use ports/adapters for FX providers, clock, persistence, and notification delivery.
- Keep API contracts stable and documented. Make breaking changes explicit and coordinated across frontend/backend.
- Do not introduce event streaming, distributed locks, CQRS, or caching by default. First establish a measured requirement.
- For async ingestion, make job execution observable and idempotent; define retry, dead-letter/manual recovery, and duplicate handling.
- Add an ADR in `docs/adr/` for significant decisions with context, options, decision, and consequences.
