# Git and change management rules

- Inspect `git status` and the diff before editing and before finishing.
- Do not discard, overwrite, reformat, or stage unrelated user changes.
- Keep changes small and cohesive. Avoid broad formatting churn.
- Use descriptive commit messages if asked to commit; do not commit automatically.
- Do not push, deploy, run destructive commands, or alter production resources without explicit authorization.
- For migrations, document deployment order and rollback/forward-fix strategy.
- Update docs when changing architecture, API behavior, configuration, or operational procedures.
