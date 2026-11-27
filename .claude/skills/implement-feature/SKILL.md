---
name: implement-feature
description: Implement an approved Radar Tỷ Giá feature across Angular, Spring Boot, and PostgreSQL with tests and documentation.
---

# Implement a feature

1. Confirm the approved scope and acceptance criteria. Inspect current code and `git status`.
2. Trace the existing feature flow end-to-end before changing it.
3. If API/data contracts change, update the contract and migration first or in a coordinated sequence.
4. Implement backend in the standard module structure (`entity`, `dto`, `repository`, `service` interface, `service/impl`, `controller`, as in `vn.radartygia.user`): domain/application logic, persistence, validation, `ApiException` error handling, `@PreAuthorize` role checks (TSC/CN/KH), and Swagger annotations.
5. Implement frontend types, API service, state, components, and loading/empty/stale/error states.
6. Add deterministic tests at the appropriate layers. Use fixed provider fixtures.
7. Run focused tests, then relevant full checks/builds. Fix root causes, not symptoms.
8. Review the final diff for secrets, unsafe defaults, precision loss, accidental scope expansion, and missing docs.
9. Report changed files, behavior, migration/deployment notes, commands run, test outcomes, and unresolved issues.
10. Do not claim completion for any check that was not run.
