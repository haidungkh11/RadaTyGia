---
paths:
  - "backend/**/*provider*/**"
  - "backend/**/*ingestion*/**"
  - "backend/**/*adapter*/**"
  - "backend/**/*client*/**"
---

# FX provider integration rules

- Integrate each external source through a dedicated adapter implementing an internal provider port.
- Keep provider DTOs and SDK types inside the adapter package.
- Normalize to a canonical observation containing pair, decimal rate, quote type, source ID, source observation time, provider record ID (if available), and metadata required for audit/debugging.
- Validate all fields before persistence. Reject or quarantine malformed, non-positive, unsupported-pair, or timestamp-invalid observations.
- Preserve the provider's original precision and timestamp semantics. Do not silently substitute server receive time for observation time.
- Configure endpoint, credentials, timeout, quotas, and symbol mappings server-side. Never accept arbitrary URLs from users.
- Respect licensing, redistribution, attribution, and rate limits. Do not scrape or bypass access controls.
- Retry only transient failures with bounded exponential backoff and jitter. Do not retry invalid credentials, schema violations, or permanent client errors indefinitely.
- Make ingestion idempotent using a key supported by the provider's semantics. Do not assume timestamp alone is unique.
- Record safe ingestion status: provider, run ID, start/end, counts, outcome, and sanitized error category. Never store credentials or raw authorization headers in logs.
- Automated tests use deterministic fixtures, not live provider calls.
