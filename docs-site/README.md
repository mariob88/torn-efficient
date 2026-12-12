# torn-efficient Documentation Site

This is the Astro + Starlight documentation site for torn-efficient, deployed to GitHub Pages at `https://mariob88.github.io/torn-efficient/`.

## Quick Start

```bash
# Install dependencies
npm ci

# Start dev server (http://localhost:4321/torn-efficient/)
npm run dev

# Build for production
npm run build

# Preview production build
npm run preview

# Full check (types + build + link validation)
npm run check

# Generate code map from Kotlin sources
npm run gen:code-map

# Validate cited paths exist
npm run check:docs

# Optimize screenshots (requires ImageMagick)
npm run screenshots
```

## Project Structure

```
docs-site/
├── astro.config.mjs          # Astro + Starlight config (site, base, i18n, sidebar)
├── package.json              # npm scripts and dependencies
├── tsconfig.json             # TypeScript config (strict)
├── public/
│   ├── .nojekyll             # Disables Jekyll on GitHub Pages
│   ├── robots.txt            # Sitemap reference
│   └── favicon.svg           # Neon exclamation glyph (add later)
├── scripts/
│   ├── check-doc-paths.mjs   # Verifies cited app/ paths exist, bans absolute links
│   ├── gen-code-map.mjs      # Generates reference/code-map.md from Kotlin sources
│   └── optimize-screenshots.sh # Converts raw PNG → WebP, crops, resizes
├── src/
│   ├── content.config.ts     # Starlight docs schema + i18n
│   ├── content/
│   │   ├── docs/
│   │   │   ├── ...           # English pages, served at the site root (30+)
│   │   │   └── es/...        # Spanish pages (mirrored)
│   │   └── i18n/
│   │       └── es.json       # Starlight UI strings in Spanish
│   ├── components/
│   │   ├── Hero.astro        # Synthwave landing hero override
│   │   ├── HeroScene.astro   # Sun + grid + mountains + stars (CSS/SVG)
│   │   ├── NeonCard.astro    # Landing card with hover glow
│   │   ├── Screenshot.astro  # Framed, captioned, zoomable image
│   │   ├── AppTab.astro      # Tab-name chip for user guide
│   │   └── TranslationNotice.astro
│   ├── styles/
│   │   ├── tokens.css        # Palette, spacing, radii, shadows (dark + light)
│   │   ├── base.css          # Typography, links, headings, focus
│   │   ├── landing.css       # Hero, grid, cards, motion
│   │   └── components.css    # Code blocks, asides, tables, screenshots
│   └── assets/
│       ├── screenshots/      # WebP screenshots from the app
│       ├── diagrams/         # Architecture diagrams (SVG)
│       └── logo.svg          # Wordmark
```

## Configuration

- **Site URL**: `https://mariob88.github.io`
- **Base path**: `/torn-efficient` (required for GitHub Pages project site)
- **Trailing slash**: `always`
- **Locales**: `en` as the `root` locale (no prefix), `es` under `/es/`; legacy `/en/...` URLs redirect to their new paths
- **Fonts**: Orbitron (display), Inter (body), JetBrains Mono (code) — self-hosted via Fontsource

## Deployment

Deployed automatically via GitHub Actions (`.github/workflows/docs.yml`) on push to `main`. The workflow:
1. Runs `npm run check` on PRs (build + link validation)
2. Builds and deploys to GitHub Pages on `main` pushes

### One-time Repository Setup (Owner)

1. Settings → Pages → **Source: GitHub Actions**
2. Settings → Environments → `github-pages` (created on first deploy)
3. If repo is private: ensure GitHub Pro/Team plan (Pages on private repos requires paid plan)

## Content Conventions

- **Frontmatter**: Every page needs `title`, `description`, and `sidebar` (label, order)
- **Links**: Always use **relative** paths (`../architecture/overview/`) or `pathWithBase()` in components. Absolute links (`/getting-started/`) break under the base path.
- **Cited paths**: Backtick paths like `app/src/main/kotlin/...` are validated by `check-doc-paths.mjs`.
- **Screenshots**: Import via `<Screenshot src={...} alt="..." />` for Astro optimization.
- **Translations**: English is source of truth. Spanish mirrors 1:1. Add `enUpdated` frontmatter when EN changes.

## Design System (Synthwave)

Palette tokens in `src/styles/tokens.css`:
- Dark: `--void` `#05030F`, `--night` `#0B0820`, `--elevated` `#120E2B`, `--magenta` `#FF2E97`, `--cyan` `#22D3EE`, `--violet` `#7A3CFF`, `--sun-core` `#FFE29A`, `--sun-edge` `#FF4D8D`, `--crimson` `#B00020`
- Light: warm sunset (`--bg` `#FFF6F0`, `--accent` `#A0104B`, `--accent-2` `#0E7490`)

Typography: Orbitron for landing title + h1/h2; Inter for body; JetBrains Mono for code.

Motion respects `prefers-reduced-motion: reduce`.

## Adding a New Page

1. Create `src/content/docs/<section>/<slug>.md` with frontmatter
2. Add sidebar entry in `astro.config.mjs` (or use autogenerate for reference)
3. Create Spanish mirror at `src/content/docs/es/<section>/<slug>.md`
4. Run `npm run check` to validate

## Updating the Code Map

```bash
npm run gen:code-map
```

This regenerates `reference/code-map.md` in both locales from the Kotlin source tree.

## Screenshots Workflow

1. Build and install debug APK on Waydroid:
   ```bash
   ./gradlew assembleDebug
   adb -s 192.168.240.112:5555 install -r app/build/outputs/apk/debug/app-debug.apk
   ```
2. Launch app and navigate to target screen
3. Capture: `adb exec-out screencap -p > raw/<screen>.png`
4. Run optimizer: `npm run screenshots` (reads `raw/`, writes `src/assets/screenshots/`)
5. Use in MDX: `<Screenshot src="../../assets/screenshots/<screen>.webp" alt="..." />`

## Troubleshooting

- **Base path issues**: Ensure all internal links are relative. Check `check-doc-paths.mjs` output.
- **Font loading**: Fonts are self-hosted via Astro Fonts API + Fontsource. No external CDN.
- **Mermaid diagrams**: Add `astro-mermaid` if needed; lazy-load to keep JS budget low.
- **Spanish parity**: Run `npm run check` — it validates file count and slugs match between locales.

## License

This documentation site is part of torn-efficient and is licensed under **GPL-3.0-or-later** — see [LICENSE](../LICENSE) in the repository root for the full text.