## What & why

<!-- One or two sentences: what changed and why. Link the issue/plan item if there is one. -->

## How it was made

<!-- Approach taken, notable decisions, anything the reviewer should know to evaluate the diff. -->

## Checklist

### Scope & process
- [ ] One logical change per commit (Conventional Commits)
- [ ] Branch named per git flow (`feature/*`, `fix/*`, `chore/*` from `develop`; `hotfix/*` from `main`)
- [ ] No secrets, tokens, or keystores in the diff

### App changes (skip if none — no files under `app/`)
- [ ] `./gradlew testDebugUnitTest` green
- [ ] `./gradlew lintDebug` clean (no rules disabled/weakened)
- [ ] `./gradlew assembleDebug` builds
- [ ] **On-device check done** — debug APK installed on the Waydroid instance, touched screens exercised, screenshots + logcat verified, no crashes or visual regressions

### Docs-site changes (skip if none — no files under `docs-site/`)
- [ ] `cd docs-site && npm run check` green (types + build + link validation)
- [ ] `node scripts/check-doc-paths.mjs` passes (every cited path exists, no absolute `](/` links)
- [ ] `node scripts/gen-code-map.mjs --check` passes (code map current if Kotlin sources changed)
- [ ] New/changed pages have `title`, `description` frontmatter and a sidebar entry; EN first, ES in the next translation pass

### Docs stay in sync (any PR that changes behavior)
- [ ] **Behavior change ⇒ docs updated in this PR** — the matching page(s) under `docs-site/src/content/docs/` reflect the new behavior. A page that contradicts the code is a bug.
- [ ] Workflow/build/tooling changes also update the repo-ops docs (`README.md`, `AGENTS.md`, `docs/gitflow.md`) in this PR

## Screenshots / evidence

<!-- On-device screenshots for app changes; site screenshots for UI-affecting docs changes (landing, new pages). -->
