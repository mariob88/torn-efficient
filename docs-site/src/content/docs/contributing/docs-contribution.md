---
title: 'Docs contribution'
description: 'How to run the docs site locally, the page conventions, link rules, screenshots, and how translations are handled.'
sidebar:
  label: 'Docs contribution'
  order: 3
---

The documentation lives in this repository under `docs-site/` (Astro + Starlight) and is deployed from `main`. English content lives in `docs-site/src/content/docs/` (the root locale) and Spanish content in `docs-site/src/content/docs/es/`.

## Running it locally

```
cd docs-site
npm ci
npm run dev          # live preview at http://localhost:4321/torn-efficient/
```

Before opening a PR that touches the site, run the check (it type-checks and does a full build):

```
npm run check        # astro check && astro build
node scripts/check-doc-paths.mjs   # every cited repo path must exist; link rules enforced
```

## Page conventions

- Each page starts with frontmatter: `title`, `description`, and `sidebar` (`label` + integer `order`). The sidebar order determines the position within its section in `astro.config.mjs`.
- Plain `.md` is fine for text-only pages. Use `.mdx` when a page imports components or images (e.g. screenshots).
- **Links**: relative links within the site, or absolute links that start with the `/torn-efficient/` base path (the site is deployed under `https://mariob88.github.io/torn-efficient/`). Do not use other absolute paths — they break on GitHub Pages.
- End pages with a short **Related** block of 2–3 cross-links, matching the existing pages.
- No stub pages: if a page does not have real content yet, do not ship a "coming soon" placeholder — leave it out of the sidebar until it exists.

## Citing code paths

When a doc cites a repo path in backticks (anything under `app/`, `docs/`, or `.github/`), that path must exist in the repository — `node scripts/check-doc-paths.mjs` verifies this on every docs PR. If you rename or move a file, update its citations in the same PR.

## Generated content

- **Code map** (`reference/code-map.md`, EN and ES) is generated from the Kotlin sources: run `npm run gen:code-map` after any change to `app/src/main/kotlin/` that adds, removes, or renames files, and commit the result.
- **Screenshots**: raw captures go in a `raw/` directory; `bash scripts/optimize-screenshots.sh <raw-dir>` crops the status bar, resizes to 900 px max width, converts to WebP (q82), strips metadata, and writes into `src/assets/screenshots/`. Never commit raw PNGs.

## Translations

- **English is the source of truth.** Write or update the EN page first; the Spanish edition (`docs-site/src/content/docs/es/`) is translated from it in a separate pass (Phase 4 of the docs plan).
- Do not translate generated files by hand: `gen-code-map.mjs` writes both language versions.
- Game terms should stay consistent with the [Glossary](/torn-efficient/reference/glossary/) — that page doubles as the translation checklist.
- **Stale-translation notice.** When you update an EN page whose ES counterpart is not updated in the same PR, mark the ES page as lagging so readers know it may be behind:

  ```mdx
  ---
  enUpdated: "2026-12-11"   # date of the latest EN change — quote it, YAML would parse a bare date as an object
  ---

  <TranslationNotice enUpdated="2026-12-11" />
  ```

  (The page must be `.mdx` for the component tag to work.) Remove both once the ES page catches up.
- **Review:** an ES page is only considered current after a fluent Spanish reader (owner or named delegate) has reviewed it.

---

**Related**
- [Contributing → PR checklist](/torn-efficient/contributing/pr-checklist/)
- [Reference → Code map](/torn-efficient/reference/code-map/)
- [Reference → Glossary](/torn-efficient/reference/glossary/)
