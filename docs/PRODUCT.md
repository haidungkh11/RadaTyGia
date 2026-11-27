# Product brief — Radar Tỷ Giá

## Product vision
A web application for monitoring foreign-exchange rates and managing the bank's cost price table (bảng giá vốn).

## Confirmed decisions
- Audience: public Internet users.
- Data source: external FX data provider(s); actual provider is not selected yet.
- Features: dashboard, bảng giá vốn, user & permission administration, audit log.
- Removed 2026-11-25 (user request): rate history ("Lịch sử tỷ giá") and alerts ("Cảnh báo"). The History and Alerts sections below are kept only as background and are out of scope.
- Deployment target for initial delivery: Docker-based deployment.
- Stack: Angular, Java Spring Boot, PostgreSQL.
- Architecture: modular monolith.

## User roles (confirmed 2026-11-25, ADR-0003)
The application requires login. Visitors see only the login and registration screens.
1. KH — Khách hàng (customer): created by self-registration. Can view the dashboard and their own profile.
2. CN — Chi nhánh (branch): granted by TSC. Permissions specific to CN are still to be defined.
3. TSC — Trụ sở chính (head office): full administration (users and roles, providers, ingestion, settings). The initial TSC account is created from deployment configuration.

## MVP feature definitions
### Dashboard
- Show latest available rate for configured pairs.
- Show pair direction, rate type, source, observed time, and freshness.
- Support loading, empty, stale, unavailable, and provider-error states.
- Do not imply a rate is executable.

- **Biến động theo ngày (2026-11-26, ADR-0007):** two stacked line charts on one calendar-day axis (7/30/90 days ending
  today, default 30).
  - Top chart: cost price NH mua/bán for the selected currency (default USD).
  - Bottom chart: USD/VND gap mua/bán (%/năm) for the selected tenor (default 1M). It uses the last session of each
    day and marks red points where |Δ| ≥ 30 bp.
  - Each chart needs its own view permission. Days without data stay empty, and when there is no data an explicit
    empty state is shown instead of the chart.

### History
- Query historical observations for a pair and bounded time range.
- Display source and quote type context.
- Define aggregation interval and timezone behavior before implementation.
- Do not interpolate missing observations as if they were real provider data.

### Alerts
- Authenticated users create, list, update, disable, and delete their own alert rules.
- Define supported operators (above/below/change percentage), evaluation cadence, deduplication, notification channel, and delivery guarantees.
- MVP may start with in-app alert events; email/push delivery is a separate decision.
- Enforce per-user quotas and abuse controls.

### Admin
- Secure admin-only area.
- Manage users and roles, provider configuration references, ingestion health, and operational settings.
- Never reveal provider secrets in UI or API responses.
- Audit security-sensitive administrative actions.

## Explicitly out of scope
- Executing FX trades, payments, or transfers.
- Guaranteeing executable bank/customer quotes.
- Financial advice or buy/sell recommendations.
- Scraping provider websites or bypassing provider terms.
- Public write access to rate ingestion or provider configuration.

## Decisions still required
1. Which provider(s) and what licensing/redistribution rights?
2. Which currencies and pairs, especially VND pairs?
3. Rate semantics: reference, midpoint, bid/ask, cash/transfer buy/sell?
4. Refresh frequency, provider quotas, freshness thresholds, and market calendar?
5. Public dashboard data coverage and API rate limits?
6. Registration: open signup, invite-only, or no user accounts for initial release?
7. Alert conditions, channels, quiet hours, quotas, and delivery guarantees?
8. Admin roles and audit requirements?
9. Production hosting, domain, TLS termination, backup, RPO/RTO, and monitoring?
10. Historical retention, expected traffic, and data volume?

## Product safety language
Use labels such as “Indicative rate” or “Reference rate” where appropriate. Show “Last updated” based on source observation time, and separately retain ingestion time. If stale, say so explicitly.
