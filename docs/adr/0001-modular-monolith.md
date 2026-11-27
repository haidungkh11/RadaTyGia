# ADR-0001: Start with a modular monolith

- Status: Proposed
- Date: 2026-11-25

## Context
The initial product has one Angular client, one Spring Boot backend, and PostgreSQL. Scale, team boundaries, provider count, and operational requirements are not yet confirmed.

## Decision
Start with a modular monolith and explicit module boundaries. Isolate provider integrations behind ports/adapters. Keep ingestion scheduling within the backend initially.

## Consequences
- Lower deployment and operational complexity for MVP.
- Easier end-to-end transactions and local development.
- Requires discipline to prevent module coupling.
- Extraction to services remains possible if future evidence justifies it.
