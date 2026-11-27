---
name: code-review
description: Review the current Radar Tỷ Giá changes for correctness, security, maintainability, and regressions. Use before merging or after implementation.
---

# Code review

Review the diff without modifying it initially. Prioritize findings by severity and cite file/line.

Check:
- Correctness against acceptance criteria and domain invariants.
- FX pair direction, decimal precision, rounding, timestamp semantics, stale data.
- Authorization, validation, secret handling, CORS/CSRF, SSRF, injection, error leakage.
- Transaction boundaries, idempotency, duplicate ingestion, timeouts/retries.
- SQL constraints, migration safety, query/index suitability.
- Angular accessibility, loading/error states, subscription lifecycle, unsafe HTML.
- API compatibility and error contract consistency.
- Test quality and missing edge cases.
- Observability without sensitive data.

Return: critical/high/medium/low findings, evidence, impact, suggested fix, tests missing, and residual risks. Do not report style preferences as defects. Do not claim a vulnerability without a concrete path.
