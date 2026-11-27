---
name: integrate-provider
description: Plan and implement an external FX data provider integration for Radar Tỷ Giá.
---

# Integrate an FX provider

1. Read the provider's official API documentation and the project's provider rules.
2. Confirm contractual access, permitted use, redistribution/display rights, attribution, quotas, and SLA. Do not assume public availability means commercial redistribution is permitted.
3. Document authentication, endpoints, symbols, pair direction, quote types, precision, timestamps, pagination/streaming, rate limits, and error codes.
4. Define a provider-specific DTO and adapter. Do not leak provider DTOs into domain or API layers.
5. Map to the canonical rate observation model. Preserve source precision and source observation time.
6. Validate currency codes, pair direction, positive rate, quote type, timestamps, and source identity.
7. Define an idempotency key from provider semantics. Handle duplicate and out-of-order observations.
8. Configure secrets outside source control and frontend code. Configure timeouts and bounded retries.
9. Add fixture-based unit tests for normal, malformed, duplicate, stale, out-of-order, quota, timeout, and authentication failure cases.
10. Add integration tests without depending on the live provider.
11. Add safe ingestion metrics and sanitized operational status.
12. Update provider documentation and ADRs. Report licensing/open questions separately from technical completion.
