// @ts-check
import { readdirSync } from 'node:fs';
import { defineConfig, fontProviders } from 'astro/config';
import starlight from '@astrojs/starlight';
import mermaid from 'astro-mermaid';

const base = '/torn-efficient';
const docsDir = new URL('./src/content/docs/', import.meta.url);

// English used to live under `/en/`, so every legacy English URL (`/torn-efficient/en/<slug>/`)
// needs a static redirect to its new, locale-less location (`/torn-efficient/<slug>/`).
// Generated from the content tree to stay in sync as pages are added or renamed.
// Redirect destinations must include the base path: Astro does not prefix it for static redirects.
const englishRedirects = Object.fromEntries(
	readdirSync(docsDir, { recursive: true })
		.map((file) => String(file).replaceAll('\\', '/'))
		.filter((file) => /\.mdx?$/.test(file) && !file.startsWith('es/') && !file.startsWith('404.'))
		.map((file) => file.replace(/\.mdx?$/, '').replace(/(^|\/)index$/, '$1').replace(/\/$/, ''))
		.map((slug) => [`/en/${slug}${slug ? '/' : ''}`, `${base}/${slug}${slug ? '/' : ''}`]),
);

// https://astro.build/config
export default defineConfig({
	site: 'https://mariob88.github.io',
	base,
	trailingSlash: 'always',
	redirects: englishRedirects,
	// Self-hosted fonts, preloaded from <Head /> (see src/components/Head.astro).
	// Subsets include latin-ext so Spanish accents (á, ñ, ¿, ¡) render correctly.
	fonts: [
		{
			provider: fontProviders.fontsource(),
			name: 'Inter',
			cssVariable: '--font-body',
			weights: [400, 500, 600],
			styles: ['normal'],
			subsets: ['latin', 'latin-ext'],
		},
		{
			provider: fontProviders.fontsource(),
			name: 'Orbitron',
			cssVariable: '--font-display',
			weights: [500, 600, 700, 800, 900],
			styles: ['normal'],
			subsets: ['latin'],
		},
		{
			provider: fontProviders.fontsource(),
			name: 'JetBrains Mono',
			cssVariable: '--font-mono',
			weights: [400, 500, 700],
			styles: ['normal'],
			subsets: ['latin', 'latin-ext'],
		},
	],
	integrations: [
		mermaid(),
		starlight({
			title: 'torn-efficient',
			description: 'An unofficial Android app for the Torn browser game — offline-first, cache-friendly, built with Compose.',
			social: [
				{ icon: 'github', label: 'GitHub', href: 'https://github.com/mariob88/torn-efficient' },
			],
			customCss: [
				'./src/styles/tokens.css',
				'./src/styles/base.css',
				'./src/styles/landing.css',
				'./src/styles/components.css',
			],
			components: {
				Head: './src/components/Head.astro',
			},
			// English is the `root` locale: the landing page and docs are served
			// directly under `/torn-efficient/`, Spanish under `/torn-efficient/es/`.
			locales: {
				root: {
					label: 'English',
					lang: 'en',
				},
				es: {
					label: 'Español',
					lang: 'es',
				},
			},
			sidebar: [
				{
					label: 'Introduction',
					items: [
						{ label: 'What is torn-efficient?', slug: 'introduction/what-is-torn-efficient' },
						{ label: 'Why it exists', slug: 'introduction/why-it-exists' },
						{ label: 'Status & disclaimer', slug: 'introduction/status-disclaimer' },
					],
				},
				{
					label: 'Getting Started',
					items: [
						{ label: 'Requirements', slug: 'getting-started/requirements' },
						{ label: 'Build & run', slug: 'getting-started/build-run' },
						{ label: 'First launch & API key', slug: 'getting-started/first-launch' },
						{ label: 'Project tour', slug: 'getting-started/project-tour' },
					],
				},
				{
					label: 'User Guide',
					items: [
						{ label: 'Status tab', slug: 'user-guide/status-tab' },
						{ label: 'At-a-glance cards', slug: 'user-guide/at-a-glance-cards' },
						{ label: 'Faction war window', slug: 'user-guide/faction-war-window' },
						{ label: 'Events & forums', slug: 'user-guide/events-forums' },
						{ label: 'Chain', slug: 'user-guide/chain' },
						{ label: 'Account', slug: 'user-guide/account' },
						{ label: 'Notifications', slug: 'user-guide/notifications' },
						{ label: 'Appearance & theming', slug: 'user-guide/appearance' },
					],
				},
				{
					label: 'Architecture',
					items: [
						{ label: 'Overview', slug: 'architecture/overview' },
						{ label: 'Offline-first data flow', slug: 'architecture/offline-first' },
						{ label: 'Module map', slug: 'architecture/module-map' },
						{ label: 'Dependency injection', slug: 'architecture/di' },
						{ label: 'Threading', slug: 'architecture/threading' },
						{ label: 'Performance rules', slug: 'architecture/performance-rules' },
						{ label: 'Invariants', slug: 'architecture/invariants' },
					],
				},
				{
					label: 'Reference',
					items: [
						{ label: 'API client & rate governor', slug: 'reference/api-client' },
						{ label: 'Torn endpoints used', slug: 'reference/endpoints' },
						{ label: 'Data & storage', slug: 'reference/data-storage' },
						{ label: 'Notifications & background work', slug: 'reference/notifications-background-work' },
						{ label: 'UI & theme', slug: 'reference/ui-theme' },
						{ label: 'Game rules', slug: 'reference/game-rules' },
						{ label: 'Glossary', slug: 'reference/glossary' },
						{ label: 'Code map', slug: 'reference/code-map' },
					],
				},
				{
					label: 'Development',
					items: [
						{ label: 'Local setup', slug: 'development/local-setup' },
						{ label: 'Testing', slug: 'development/testing' },
						{ label: 'CI & push guard', slug: 'development/ci-push-guard' },
						{ label: 'Release flow', slug: 'development/release-flow' },
						{ label: 'Conventions', slug: 'development/conventions' },
					],
				},
				{
					label: 'Contributing',
					items: [
						{ label: 'Git flow', slug: 'contributing/git-flow' },
						{ label: 'Commits & PRs', slug: 'contributing/commits-prs' },
						{ label: 'PR checklist', slug: 'contributing/pr-checklist' },
						{ label: 'Docs contribution', slug: 'contributing/docs-contribution' },
						{ label: 'Agent rules', slug: 'contributing/agent-rules' },
					],
				},
				{
					label: 'Project',
					items: [
						{ label: 'Roadmap & scope', slug: 'project/roadmap' },
						{
							label: 'Decisions (ADR)',
							items: [
								{ label: 'All decisions', slug: 'project/decisions' },
								{ label: 'ADR-001 · v0 scope & Compose', slug: 'project/decisions/adr-001-scope-ui-toolkit' },
								{ label: 'ADR-002 · Native core over WebView', slug: 'project/decisions/adr-002-native-core-over-webview' },
								{ label: 'ADR-003 · Manual dependency injection', slug: 'project/decisions/adr-003-manual-di' },
								{ label: 'ADR-004 · Fixed refresh cadence', slug: 'project/decisions/adr-004-fixed-refresh-cadence' },
								{ label: 'ADR-005 · Destructive Room migrations', slug: 'project/decisions/adr-005-destructive-room-migrations' },
								{ label: 'ADR-006 · No PR merged without owner review', slug: 'project/decisions/adr-006-owner-review-required' },
								{ label: 'ADR-007 · Read-only API premise', slug: 'project/decisions/adr-007-read-only-api-premise' },
							],
						},
					],
				},
			],
		}),
	],
});