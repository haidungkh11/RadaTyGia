# Theme (Berry-based)

SCSS theme adapted from the MIT-licensed **Berry Free Angular Admin Template** by CodedThemes
(https://github.com/codedthemes/berry-free-angular-admin-template), see `BERRY-LICENSE.txt`.

Changes from upstream:
- Google Fonts imports removed; Roboto is self-hosted via `@fontsource/roboto`.
- Berry icon font and Phosphor icons removed; only Tabler Icons (`fonts/tabler`) are kept.
- No Berry branding, logos, demo data, or tracking scripts are used.

Colors (preset-1): primary `#2196f3`, secondary `#673ab7`, body `#e3f2fd` — see `settings/color-variables.scss`.
Edit project-specific overrides in `src/styles.scss`, not in these files, so upstream updates stay mergeable.
