---
name: api-contract
description: Design or review REST API contracts between the Angular client and Spring Boot backend.
---

# API contract workflow

1. Inspect existing API conventions and versioning before proposing a new endpoint.
2. Define resource, method, path, query parameters, request DTO, response DTO, status codes, validation, pagination, and error shape.
3. For FX rates, include explicit `baseCurrency`, `quoteCurrency`, decimal `rate`, `source`, `observedAt`, `ingestedAt`, and freshness/status metadata as appropriate.
4. Represent precision-sensitive decimals as JSON strings unless the existing contract has a documented safe decimal convention. Never parse authoritative values into JS floating point.
5. Define UTC timestamp format (ISO-8601 with offset/Z) and clarify observation versus ingestion time.
6. Define behavior for unknown pairs, missing data, stale data, provider outage, invalid range, and unauthorized access.
7. Keep provider-specific fields out of public DTOs unless explicitly part of the product contract.
8. Update OpenAPI/API docs and contract tests. Check backward compatibility with the frontend.
