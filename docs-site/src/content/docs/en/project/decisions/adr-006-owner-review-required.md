---
title: 'No PR merged without owner review (ADR-006)'
description: The governance rule that every change is admitted only through a reviewed pull request.
sidebar: { order: 6, label: 'ADR-006 · No PR merged without owner review' }
date: 2026-11-30
status: accepted
---

## Context

This repository is developed with AI agents in the loop, which makes it easy to land a large number of changes quickly. The owner needs a single, unambiguous gate so that no change reaches `main` or `develop` without being seen by a human who can be held accountable for it.

## Decision

**Every change enters only through a pull request**, and no PR is merged without the explicit consent or review of the owner (or a named delegate). Direct pushes to `main`/`develop` are blocked locally by the `pre-push` hook and in CI by the push-guard workflow.

## Consequences

- The merge history on protected branches is a record of reviewed, intentional decisions — an agent can never silently land work.
- Agents may open PRs and run CI, but they stop at "ready for review"; merging is a human action.
- This rule is recorded in `AGENTS.md` (owner's extra rules) and enforced by tooling as best-effort on GitHub Free.

## References

`AGENTS.md`, `docs/gitflow.md`, `.github/workflows/push-guard.yml`.
