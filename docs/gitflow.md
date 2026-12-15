# Git flow — simple guide

This repository follows **git flow**, simplified to what we actually use.
All agents and contributors MUST follow this — it is also enforced by branch protection.

## Branches

| Branch      | Lifetime | Purpose                                                        |
|-------------|----------|----------------------------------------------------------------|
| `main`      | permanent| Always shippable. Tagged releases (`vX.Y.Z`).                 |
| `develop`   | permanent| Integration branch. Work is merged here first.                |
| `feature/*` | short    | New features. Branch from `develop`.                          |
| `fix/*`     | short    | Bug fixes. Branch from `develop`.                             |
| `hotfix/*`  | short    | Urgent fixes. Branch from `main`.                             |
| `release/*` | short    | Optional: stabilisation before a release. Branch from `develop`. |

## The rules

1. **Never push directly to `main` or `develop`.** Every change goes in through a pull request. Enforced by the `hooks/pre-push` hook (enable with `git config core.hooksPath hooks`) and the CI `Push guard` workflow (GitHub Free cannot require PRs server-side on private repos, so follow this rule regardless of tooling).
2. All changes enter through **PRs**: branch → commit → push → PR → review + CI → merge.
3. PRs from `feature/*` / `fix/*` / `release/*` target **`develop`**.
4. PRs from `hotfix/*` target **`main`**, then are merged back into `develop`.
5. Releasing means a PR from `develop` to `main`, followed by a tag `vX.Y.Z` on `main`.
6. Merge style: **merge commit** into `develop` (keeps feature history readable), **squash** into `main` (clean, one commit per change).
7. Commits use **Conventional Commits** (`feat:`, `fix:`, `chore:`, `docs:`, `refactor:`, `test:`).

## Day-to-day flow

```bash
# start work (always from develop, except hotfixes which start from main)
git checkout develop && git pull
git checkout -b feature/my-feature

# work, commit with conventional messages
git add -p && git commit -m "feat: add my feature"

# push and open a PR against develop
git push -u origin feature/my-feature
```

When the PR is approved and CI is green, it is merged into `develop` and the branch is deleted.

## Worktrees

Do work on each branch in its own **git worktree** instead of switching branches in the main
checkout. This keeps the main checkout clean and lets several PRs be worked on in parallel
(e.g. one per agent session) without stashing or checkout ping-pong.

```bash
# one worktree per branch, named after the topic, next to the main checkout
git worktree add ../torn-efficient-<topic> -b feature/<name> origin/develop   # features / fixes
git worktree add ../torn-efficient-<topic> -b hotfix/<name> origin/main       # hotfixes

# work, commit, push and open the PR exactly like the day-to-day flow above

# after the PR is merged:
git worktree remove ../torn-efficient-<topic>
git worktree prune   # clean up stale bookkeeping
```

Rules of thumb:

- The **main checkout stays on `develop`** (or `main` for releases) and is used for fetches,
  merges and release work. Feature/fix/hotfix branches live in their worktrees.
- Name each worktree after its branch topic: `torn-efficient-chain-api` for
  `feature/chain-api-layer`, `torn-efficient-crash-fix` for `fix/crash-fix`, and so on.
- A branch can only be checked out in one worktree at a time. Worktrees share the same
  repository config, so `git config core.hooksPath hooks` and credentials are set once.
- Remove the worktree as soon as its PR is merged; never keep worktrees for merged branches.

## Releasing

```bash
# 1. PR develop -> main (review, CI, squash merge)
# 2. tag the release on main
git checkout main && git pull
git tag -a v1.0.0 -m "release v1.0.0"
git push origin v1.0.0
# 3. sync main back into develop
#    (the back-merge is the ONE authorized --no-verify: it carries already-
#     merged, reviewed commits)
git checkout develop && git merge main --no-ff
git push --no-verify origin develop
```

Pushing the `v*` tag runs the `Release` workflow: it builds and verifies the
signed APK and then publishes it as a GitHub Release
(`torn-efficient-<tag>.apk` plus `SHA256SUMS`), with generated release notes.
With the `release` environment configured with required reviewers, the run
waits for an approval before building (see `docs/release-signing.md`).

## Hotfix flow

```bash
git checkout main && git pull
git checkout -b hotfix/crash-fix
# fix, commit, push, PR hotfix/crash-fix -> main (merge), then merge back to develop
```

## Diagram

```
        ┌────────┐   PR   ┌─────────┐  release PR  ┌──────┐
        │ feature│ ──────> │develop │ ────────────> │ main │  (tags vX.Y.Z)
        └────────┘         └─────────┘               └──┬───┘
        ┌────────┐   PR   ┌─────────┐ <── back-merge ───┘
        │  fix   │ ──────> │develop │
        └────────┘         └─────────┘
        ┌────────┐   PR   ┌──────┐  back-merge  ┌─────────┐
        │ hotfix │ ──────> │ main│ ────────────> │develop │
        └────────┘         └──────┘              └─────────┘
```
