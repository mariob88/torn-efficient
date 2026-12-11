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
			// One sidebar serves both locales: each item carries a `translations`
			// record so Starlight renders the Spanish labels under /es/ (the ES page
			// frontmatter holds the canonical wording); English is the fallback.
			sidebar: [
				{
					label: 'Introduction',
					translations: { es: 'Introducción' },
					items: [
						{ label: 'What is torn-efficient?', slug: 'introduction/what-is-torn-efficient', translations: { es: '¿Qué es torn-efficient?' } },
						{ label: 'Why it exists', slug: 'introduction/why-it-exists', translations: { es: 'Por qué existe' } },
						{ label: 'Status & disclaimer', slug: 'introduction/status-disclaimer', translations: { es: 'Estado y aviso legal' } },
					],
				},
				{
					label: 'Getting Started',
					translations: { es: 'Primeros pasos' },
					items: [
						{ label: 'Requirements', slug: 'getting-started/requirements', translations: { es: 'Requisitos' } },
						{ label: 'Build & run', slug: 'getting-started/build-run', translations: { es: 'Compilar y ejecutar' } },
						{ label: 'First launch & API key', slug: 'getting-started/first-launch', translations: { es: 'Primer arranque y clave API' } },
						{ label: 'Project tour', slug: 'getting-started/project-tour', translations: { es: 'Recorrido por el proyecto' } },
					],
				},
				{
					label: 'User Guide',
					translations: { es: 'Guía de usuario' },
					items: [
						{ label: 'Status tab', slug: 'user-guide/status-tab', translations: { es: 'Pestaña Estado' } },
						{ label: 'At-a-glance cards', slug: 'user-guide/at-a-glance-cards', translations: { es: 'Tarjetas de un vistazo' } },
						{ label: 'Faction war window', slug: 'user-guide/faction-war-window', translations: { es: 'Ventana de guerra de facción' } },
						{ label: 'Events & forums', slug: 'user-guide/events-forums', translations: { es: 'Eventos y foros' } },
						{ label: 'Chain', slug: 'user-guide/chain', translations: { es: 'Cadena' } },
						{ label: 'Account', slug: 'user-guide/account', translations: { es: 'Cuenta' } },
						{ label: 'Notifications', slug: 'user-guide/notifications', translations: { es: 'Notificaciones' } },
						{ label: 'Appearance & theming', slug: 'user-guide/appearance', translations: { es: 'Apariencia y temas' } },
					],
				},
				{
					label: 'Architecture',
					translations: { es: 'Arquitectura' },
					items: [
						{ label: 'Overview', slug: 'architecture/overview', translations: { es: 'Visión general' } },
						{ label: 'Offline-first data flow', slug: 'architecture/offline-first', translations: { es: 'Flujo de datos offline-first' } },
						{ label: 'Module map', slug: 'architecture/module-map', translations: { es: 'Mapa de módulos' } },
						{ label: 'Dependency injection', slug: 'architecture/di', translations: { es: 'Inyección de dependencias' } },
						{ label: 'Threading', slug: 'architecture/threading', translations: { es: 'Threading' } },
						{ label: 'Performance rules', slug: 'architecture/performance-rules', translations: { es: 'Reglas de rendimiento' } },
						{ label: 'Invariants', slug: 'architecture/invariants', translations: { es: 'Invariantes' } },
					],
				},
				{
					label: 'Reference',
					translations: { es: 'Referencia' },
					items: [
						{ label: 'API client & rate governor', slug: 'reference/api-client', translations: { es: 'Cliente API y regulador de tasa' } },
						{ label: 'Torn endpoints used', slug: 'reference/endpoints', translations: { es: 'Endpoints de Torn usados' } },
						{ label: 'Data & storage', slug: 'reference/data-storage', translations: { es: 'Datos y almacenamiento' } },
						{ label: 'Notifications & background work', slug: 'reference/notifications-background-work', translations: { es: 'Notificaciones y trabajo en segundo plano' } },
						{ label: 'UI & theme', slug: 'reference/ui-theme', translations: { es: 'Interfaz y tema' } },
						{ label: 'Game rules', slug: 'reference/game-rules', translations: { es: 'Reglas del juego' } },
						{ label: 'Glossary', slug: 'reference/glossary', translations: { es: 'Glosario' } },
						{ label: 'Code map', slug: 'reference/code-map', translations: { es: 'Code map' } },
					],
				},
				{
					label: 'Development',
					translations: { es: 'Desarrollo' },
					items: [
						{ label: 'Local setup', slug: 'development/local-setup', translations: { es: 'Entorno local' } },
						{ label: 'Testing', slug: 'development/testing', translations: { es: 'Pruebas' } },
						{ label: 'CI & push guard', slug: 'development/ci-push-guard', translations: { es: 'CI y protección de push' } },
						{ label: 'Release flow', slug: 'development/release-flow', translations: { es: 'Flujo de releases' } },
						{ label: 'Conventions', slug: 'development/conventions', translations: { es: 'Convenciones' } },
					],
				},
				{
					label: 'Contributing',
					translations: { es: 'Contribuciones' },
					items: [
						{ label: 'Git flow', slug: 'contributing/git-flow', translations: { es: 'Flujo de ramas' } },
						{ label: 'Commits & PRs', slug: 'contributing/commits-prs', translations: { es: 'Commits y PRs' } },
						{ label: 'PR checklist', slug: 'contributing/pr-checklist', translations: { es: 'Checklist de PR' } },
						{ label: 'Docs contribution', slug: 'contributing/docs-contribution', translations: { es: 'Contribución de docs' } },
						{ label: 'Agent rules', slug: 'contributing/agent-rules', translations: { es: 'Reglas para agentes' } },
					],
				},
				{
					label: 'Project',
					translations: { es: 'Proyecto' },
					items: [
						{ label: 'Roadmap & scope', slug: 'project/roadmap', translations: { es: 'Hoja de ruta y alcance' } },
						{ label: 'Changelog', slug: 'project/changelog', translations: { es: 'Registro de cambios' } },
						{ label: 'FAQ & troubleshooting', slug: 'project/faq', translations: { es: 'Preguntas y solución de problemas' } },
						{
							label: 'Decisions (ADR)',
							translations: { es: 'Decisiones (ADR)' },
							items: [
								{ label: 'All decisions', slug: 'project/decisions', translations: { es: 'Todas las decisiones' } },
								{ label: 'ADR-001 · v0 scope & Compose', slug: 'project/decisions/adr-001-scope-ui-toolkit', translations: { es: 'ADR-001 · Alcance v0 y Compose' } },
								{ label: 'ADR-002 · Native core over WebView', slug: 'project/decisions/adr-002-native-core-over-webview', translations: { es: 'ADR-002 · Núcleo nativo sobre WebView' } },
								{ label: 'ADR-003 · Manual dependency injection', slug: 'project/decisions/adr-003-manual-di', translations: { es: 'ADR-003 · Inyección de dependencias manual' } },
								{ label: 'ADR-004 · Fixed refresh cadence', slug: 'project/decisions/adr-004-fixed-refresh-cadence', translations: { es: 'ADR-004 · Cadencia fija de refresco' } },
								{ label: 'ADR-005 · Destructive Room migrations', slug: 'project/decisions/adr-005-destructive-room-migrations', translations: { es: 'ADR-005 · Migraciones destructivas de Room' } },
								{ label: 'ADR-006 · No PR merged without owner review', slug: 'project/decisions/adr-006-owner-review-required', translations: { es: 'ADR-006 · Revisión del propietario obligatoria' } },
								{ label: 'ADR-007 · Read-only API premise', slug: 'project/decisions/adr-007-read-only-api-premise', translations: { es: 'ADR-007 · Premisa de API de solo lectura' } },
							],
						},
					],
				},
			],
		}),
	],
});