# Decisions to confirm before implementation

| Topic | Current direction | Open decision |
|---|---|---|
| Audience | Public Internet, app behind login | Countries/regions served and legal notices; whether any rate data should be public |
| FX source | External provider | Provider name, contract, licensing, attribution, quotas |
| Rate semantics | Not yet defined | Reference/mid/bid/ask/buy/sell and cash/transfer |
| Currency coverage | Not yet defined | Initial currency codes and pairs |
| Refresh | Not yet defined | Polling/streaming, frequency, market calendar |
| Freshness | Not yet defined | Stale threshold per source/pair |
| History | Supported | Granularity, range limits, retention |
| Alerts | User-configured | Operators, channels, cadence, deduplication, quotas |
| Accounts | **Decided (ADR-0003):** local accounts, open self-registration as KH, JWT, env-bootstrapped TSC admin | Email verification, password reset, rate limits, CN-specific permissions |
| Admin | Protected console | MFA, role model, audit scope |
| Deployment | Docker Compose | Hosting provider, domain, TLS, production topology |
| Scale | Unknown | Expected traffic, ingestion volume, availability target |
| Recovery | Required before production | Backup frequency, RPO/RTO, restore testing |

Do not silently decide unresolved business, provider, security, or operational requirements. Record approved choices in ADRs and update this document.
