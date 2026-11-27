# Living requirements rules

The user explicitly requires that every requirement, condition, constraint, convention, and piece of business logic they give is kept up to date in `CLAUDE.md` and `.claude/`. Apply this on every turn.

## When to update
- The user states a new requirement, condition, validation rule, business rule, or UI/UX convention.
- The user changes, narrows, or reverses an earlier decision.
- An open decision in `docs/DECISIONS-TO-CONFIRM.md` or `docs/DEVELOPMENT-DECISIONS.md` gets answered.
- A version, tool, command, or project-structure convention is chosen or changed.

## Where to record
| Kind of information | Destination |
|---|---|
| Project-wide rule, domain invariant, versions, commands | `CLAUDE.md` |
| Angular / frontend convention | `.claude/rules/02-frontend-angular.md` |
| Spring Boot / backend convention | `.claude/rules/03-backend-spring.md` |
| Schema / SQL / data rule | `.claude/rules/04-postgresql.md` |
| Security rule | `.claude/rules/05-security.md` |
| Testing rule | `.claude/rules/06-testing.md` |
| Provider / ingestion rule | `.claude/rules/08-provider-integration.md` |
| Docker / deployment rule | `.claude/rules/09-docker-deployment.md` |
| Change to how a workflow is performed | the matching `.claude/skills/<skill>/SKILL.md` |
| Significant architectural or product decision | new `docs/adr/NNNN-*.md` + update decision tables in `docs/` |
| Product behavior / feature definition | `docs/PRODUCT.md` (and summary in `CLAUDE.md` if it is a hard rule) |

## How
1. Make the edit in the same turn as the code change (or immediately, if no code change).
2. Edit the existing statement instead of appending a contradictory one; remove superseded text.
3. Add a dated entry (`YYYY-MM-DD: ...`) to the "Requirement change log" in `CLAUDE.md`.
4. If a new request conflicts with a recorded requirement, point out the conflict and ask before changing either.
5. In the final response, list which instruction files were updated.
6. Record only confirmed decisions. Assumptions stay marked as open questions.
