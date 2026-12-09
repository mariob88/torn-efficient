// @ts-check
import { defineConfig } from 'astro/config';
import starlight from '@astrojs/starlight';

// https://astro.build/config
export default defineConfig({
	site: 'https://mariob88.github.io',
	base: '/torn-efficient',
	trailingSlash: 'always',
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