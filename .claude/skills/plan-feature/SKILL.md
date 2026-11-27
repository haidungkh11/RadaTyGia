---
name: plan-feature
description: Create an implementation plan for a Radar Tỷ Giá feature before coding. Use for new features, cross-layer changes, or unclear requirements.
---

# Plan a feature

1. Read `CLAUDE.md`, relevant rules, product docs, and the existing code paths.
2. Restate the user problem and acceptance criteria. Separate confirmed facts from assumptions.
3. Identify impacted frontend, backend, database, integrations, security, and operations.
4. Define the domain behavior, including FX pair direction, precision, timestamps, freshness, and failure behavior where relevant.
5. Draft API request/response examples and migration outline if contracts/data change.
6. List alternatives and trade-offs. Prefer the smallest maintainable implementation.
7. Define unit, integration, UI, and security tests.
8. Present files likely to change, risks, open questions, and phased steps.
9. Do not edit files until the user approves the plan when the change is architectural, security-sensitive, or materially changes persisted data/public API.
