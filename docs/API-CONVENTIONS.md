# API conventions

- Base path: `/api/v1` (proposed; confirm existing conventions).
- JSON property names: lower camel case.
- Timestamps: ISO-8601 UTC instants, e.g. `2026-11-25T04:15:00Z`.
- Precision-sensitive decimal values: serialize as strings, e.g. `"25000.125000"`; do not parse into JavaScript `number`.
- Currency codes: uppercase ISO 4217 strings.
- Pair direction: always explicit `baseCurrency` and `quoteCurrency`.
- List endpoints: bounded pagination with documented defaults and maximums.
- Errors: stable machine-readable code, human-readable detail, correlation ID; no stack traces.
- Validation: reject malformed currency codes, equal base/quote, invalid time ranges, non-positive rates, and excessive range sizes.
- Cache policy: only cache data with a documented freshness policy; never serve stale data as current without stale metadata.
- Auth: document which endpoints are public and which require roles/scopes.

Illustrative rate response:
```json
{
  "baseCurrency": "USD",
  "quoteCurrency": "VND",
  "rate": "25000.125000",
  "rateType": "INDICATIVE",
  "source": "PROVIDER_CODE",
  "observedAt": "2026-11-25T04:15:00Z",
  "ingestedAt": "2026-11-25T04:15:03Z",
  "freshness": "FRESH"
}
```
This is an example only; do not invent a real provider or real market value.
