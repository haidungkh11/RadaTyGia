---
name: release-check
description: Prepare a release-readiness checklist for Radar Tỷ Giá without deploying automatically.
---

# Release readiness

1. Inspect branch, working tree, diff, and release scope.
2. Verify frontend lint, typecheck, tests, and production build commands actually available.
3. Verify backend tests, integration tests, static checks, and packaged build.
4. Review database migration order, compatibility, backup/restore plan, and rollback/forward-fix.
5. Check configuration and secrets are externalized; verify health/readiness checks and timeouts.
6. Check provider outage behavior, stale-rate labeling, ingestion idempotency, and monitoring/alerting.
7. Review authentication/authorization, TLS, CORS/CSRF, rate limits, and error redaction. Confirm `app.bootstrap.admin.allow-weak-password` is false/unset and the admin password meets the 12-72 char rule.
8. Produce a go/no-go report with evidence and blockers.
9. Do not deploy, push, tag, or run production migrations. Those require explicit user instruction and target confirmation.
