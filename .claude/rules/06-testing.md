# Testing and quality rules

- Tests must verify behavior, not merely implementation details.
- Cover happy path, validation failures, boundary values, stale/unavailable provider data, duplicate ingestion, and authorization where relevant.
- FX tests must include pair direction, decimal precision, rounding, zero/negative rejection, and timestamps/timezones.
- Use deterministic clocks and fixed provider fixtures; do not depend on live FX providers in ordinary automated tests.
- Integration tests should use an isolated test database or supported containerized test environment, never shared/prod data.
- Avoid brittle sleeps. Use controllable clocks, polling with deadlines, or deterministic synchronization.
- Do not mock the domain logic under test. Mock external boundaries.
- Run the narrowest relevant test first, then broader checks. Report exact commands and outcomes.
- Never weaken/remove a failing test without explaining the underlying defect and getting approval when behavior changes.
