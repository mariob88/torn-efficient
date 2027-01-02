# AGENTS.md

Rules for AI agents working in this repository (humans too — this file is shared).
Read this **before** making any change. When in doubt, ask before acting.

## 1. Branching & PRs — mandatory
- This repo follows **git flow**: read [docs/gitflow.md](docs/gitflow.md) and follow it exactly.
- **All changes are admitted only through pull requests.** Never push directly to `main` or `develop`.
  - Enforcement (GitHub Free plan, best effort): the pre-push hook `hooks/pre-push` blocks direct pushes locally, and the CI `Push guard` workflow fails on any non-merge commit landed on `main`/`develop`. Treat this as an absolute rule regardless of tooling.
- After cloning, enable the guard hook once: `git config core.hooksPath hooks`.
- Work happens on short-lived branches: `feature/*`, `fix/*`, `chore/*` (from `develop`), `hotfix/*` (from `main`). Docs work uses `docs/*` or `chore/docs-*`.
- Do branch work in dedicated **git worktrees** (one worktree per branch, named after the topic; see [Git flow → Worktrees](docs/gitflow.md#worktrees)). Keep the main checkout on `develop`, and remove the worktree once its PR is merged.
- PRs target `develop` (releases and hotfixes target `main`), and must be green on CI + reviewed before merging.
- This repo holds two toolchains: the Android app (`app/`, Gradle) and the documentation site (`docs-site/`, npm). Keep a PR scoped to one concern; use the matching quality gates from §3 for each area you touch.
- Do not merge or force-push on behalf of the user unless explicitly asked.
- The **only** authorized `--no-verify` bypass of the push hook is the back-merge from `main` into `develop` (see the release flow in [docs/gitflow.md](docs/gitflow.md)).

## 2. Commits
- **Conventional Commits** only: `feat:`, `fix:`, `chore:`, `docs:`, `refactor:`, `test:`.
- One logical change per commit. Keep PRs small and focused — one concern per PR.

## 3. Build & quality gates
- **App changes** — before opening/updating a PR, run locally:
  ```
  ./gradlew testDebugUnitTest lintDebug
  ```
- **Docs-site changes** (`docs-site/`) — before opening/updating a PR, run locally:
  ```
  cd docs-site && npm ci
  npm run check            # astro check (types/frontmatter) + full build with link validation
  node scripts/check-doc-paths.mjs   # every cited repo path must exist; no absolute `](/` links
  node scripts/gen-code-map.mjs --check   # generated code map is current
  ```
- **On-device check — mandatory for app changes.** Before declaring development done (PR ready, or reporting a task complete):
  - Build the debug APK: `./gradlew assembleDebug` (JDK 17).
  - Install it on the active Waydroid instance: `adb -s 192.168.240.112:5555 install -r app/build/outputs/apk/debug/app-debug.apk`.
  - Launch it (`am start -n com.torn.efficient/.MainActivity`), exercise the screens touched by the change (navigate with `adb shell input tap/swipe`), and verify with screenshots (`adb exec-out screencap -p`) and `logcat` for crashes.
  - Fix any crash, error, or visual regression found there, and re-verify. "Done" is only allowed once the app works on the device.
  - Docs-only PRs (no files under `app/`) are exempt from this check; the docs-site gates above are their equivalent.
- **Parallel-agent device testing (shared Waydroid).** Several agents may test against the one Waydroid instance at the same time:
  - Give each agent stream its own applicationId: `./gradlew assembleDebug -PagentId=<slug>` (or `AGENT_ID=<slug>`) builds the debug APK as `com.torn.efficient.<slug>`, installing side-by-side with the base package. Release builds are unaffected.
  - Launch suffixed builds with the fully-qualified component: `am start -n com.torn.efficient.<slug>/com.torn.efficient.MainActivity` (the relative `.MainActivity` form resolves against the suffixed package and fails).
  - Reset one agent's state with `pm clear com.torn.efficient.<slug>` — never by restarting the container.
  - Clean up finished verifications with `tools/test-packages` (`list`, `uninstall <slug>`, `uninstall --all`) so the container doesn't accumulate stale suffixed packages; it never removes the base `com.torn.efficient` install.
  - Serialize device-wide operations (Waydroid session restarts, density/locale/rotation changes) with `tools/device-lock <command>`; per-package operations (install, am start, pm clear, screencap, logcat) stay parallel.
- Do not disable, weaken, or delete tests, lint, or CI to make a change pass.
- The CI check (`Build and test`) is **required** for any merge; make it pass, don't bypass it.

## 4. App constraints (torn-efficient)
- **Kotlin only** for new code. No Java.
- Keep the app **fluid and light**: do not add new dependencies, plugins, or frameworks without a clear justification stated in the PR description.
- `minSdk = 24`, `targetSdk = 37`, `compileSdk = 37.2`. Do not bump SDK or toolchain versions without an explicit decision recorded in the PR.
- No secrets, tokens, or keystores in the repo (see `.gitignore`).

## 5. Documentation
- If you change the workflow, build, tooling, or public behavior, update the matching doc (`README.md`, `docs/gitflow.md`, this file) **in the same PR**.
- The documentation site lives in `docs-site/` (Astro + Starlight; English in `src/content/docs/`, Spanish in `src/content/docs/es/`). It is the source of truth for user guide, architecture, reference and development docs: <https://mariob88.github.io/torn-efficient/>
- **Behavior change ⇒ docs PR.** Any change to app behavior, workflow, or architecture must update the matching site page (English) in the same PR; a page that contradicts the code is a bug. Spanish follows in the next translation pass — see [Contributing → Docs contribution](https://mariob88.github.io/torn-efficient/contributing/docs-contribution/) for the "English first" rule, link rules, and the translation workflow (including `TranslationNotice` for stale ES pages).

## 6. Subagent Routing Rules
- NEVER perform multi-file searches, codebase discovery, or broad `grep`/`glob` exploration directly in the main session.
- ALWAYS delegate codebase exploration, file finding, and dependency tracing to the `@explore` subagent using the `task` tool first. Just do it in case of fallback.
- Only read specific files directly after `@explore` returns the exact file paths and line numbers needed for editing.

## 7. Working rules
- Keep working until the whole task is complete. Do not stop to report progress.
- Never end a message by announcing a next step. Perform it immediately with a tool call.
- Only finish when everything is implemented and you have verified it builds/runs.

## 8. Compaction Rules
When summarizing this session for compaction:
- Do NOT summarize exploration steps as open tasks.
- Explicitly list the finalized implementation steps, exact file paths, and code changes already agreed upon.
- State clearly at the top: "PLANNING IS COMPLETE. Proceed immediately to editing files without re-reading the codebase."

## 9. Owner's extra rules
<!-- The owner adds their own rules below. Respect them as mandatory. -->
- Do not merge PRs without the explicit consent or the review of the owner before.
