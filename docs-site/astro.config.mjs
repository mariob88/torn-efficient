// @ts-check
import { defineConfig, fontProviders } from 'astro/config';
import starlight from '@astrojs/starlight';

// https://astro.build/config
export default defineConfig({
	site: 'https://mariob88.github.io',
	base: '/torn-efficient',
	trailingSlash: 'always',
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
		starlight({
			title: 'torn-efficient',
			description: 'An unofficial Android app for the Torn browser game — offline-first, cache-friendly, built with Compose.',
			social: [
				{ icon: 'github', label: 'GitHub', href: 'https://github.com/mariob88/torn-efficient' },
			],
			defaultLocale: 'en',
			customCss: [
				'./src/styles/tokens.css',
				'./src/styles/base.css',
				'./src/styles/landing.css',
				'./src/styles/components.css',
			],
			components: {
				Head: './src/components/Head.astro',
			},
			locales: {
				en: {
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
					],
				},
				{
					label: 'Reference',
					items: [
						{ label: 'API client & rate governor', slug: 'reference/api-client' },
					],
				},
				{
					label: 'Development',
					items: [
						{ label: 'Local setup', slug: 'development/local-setup' },
					],
				},
				{
					label: 'Contributing',
					items: [
						{ label: 'Git flow', slug: 'contributing/git-flow' },
					],
				},
				{
					label: 'Project',
					items: [
						{ label: 'Roadmap & scope', slug: 'project/roadmap' },
					],
				},
			],
		}),
	],
});