---
title: 'torn-efficient'
description: 'An unofficial Android app for the Torn browser game — offline-first, cache-friendly, built with Compose.'
template: splash
---

<Hero />

<NeonCard
  href="/torn-efficient/getting-started/requirements/"
  icon={<svg width="48" height="48" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.5"><path d="M12 2L2 7l10 5 10-5-10-5zM2 17l10 5 10-5M2 12l10 5 10-5"/></svg>}
  title="Getting Started"
  description="Requirements, build commands, first launch, and API key setup."
/>

<NeonCard
  href="/torn-efficient/architecture/overview/"
  icon={<svg width="48" height="48" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.5"><rect x="3" y="3" width="7" height="7" rx="1"/><rect x="14" y="3" width="7" height="7" rx="1"/><rect x="3" y="14" width="7" height="7" rx="1"/><rect x="14" y="14" width="7" height="7" rx="1"/></svg>}
  title="Architecture"
  description="Offline-first data flow, module map, DI, threading, and invariants."
/>

<NeonCard
  href="/torn-efficient/user-guide/status-tab/"
  icon={<svg width="48" height="48" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.5"><path d="M3 9l9-7 9 7v11a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z"/><polyline points="9 22 9 12 15 12 15 22"/></svg>}
  title="User Guide"
  description="Status, at-a-glance cards, faction war, events, chain, and more."
/>

<NeonCard
  href="/torn-efficient/reference/api-client/"
  icon={<svg width="48" height="48" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.5"><circle cx="12" cy="12" r="10"/><line x1="2" y1="12" x2="22" y2="12"/><path d="M12 2a15.3 15.3 0 0 1 4 10 15.3 15.3 0 0 1-4 10 15.3 15.3 0 0 1-4-10 15.3 15.3 0 0 1 4-10z"/></svg>}
  title="Reference"
  description="API client, endpoints, data storage, notifications, UI theme, and glossary."
/>

<NeonCard
  href="/torn-efficient/development/local-setup/"
  icon={<svg width="48" height="48" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.5"><polyline points="16 18 22 12 16 6"/><polyline points="8 6 2 12 8 18"/></svg>}
  title="Development"
  description="Local setup, testing, CI, release flow, and coding conventions."
/>

<NeonCard
  href="/torn-efficient/project/roadmap/"
  icon={<svg width="48" height="48" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.5"><path d="M13 2L3 14h9l-1 8 10-12h-9l1-8z"/></svg>}
  title="Project"
  description="Roadmap, ADRs, actions draft, limitations, changelog, and FAQ."
/>

import Hero from '../../components/Hero.astro';
import NeonCard from '../../components/NeonCard.astro';