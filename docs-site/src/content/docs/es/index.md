---
title: 'torn-efficient'
description: 'Una app no oficial de Android para el juego de navegador Torn — offline-first, cache-friendly, construida con Compose.'
template: splash
---

<Hero />

<NeonCard
  href="/torn-efficient/es/getting-started/requirements/"
  icon={<svg width="48" height="48" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.5"><path d="M12 2L2 7l10 5 10-5-10-5zM2 17l10 5 10-5M2 12l10 5 10-5"/></svg>}
  title="Primeros pasos"
  description="Requisitos, comandos de compilación, primer arranque y configuración de la clave API."
/>

<NeonCard
  href="/torn-efficient/es/architecture/overview/"
  icon={<svg width="48" height="48" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.5"><rect x="3" y="3" width="7" height="7" rx="1"/><rect x="14" y="3" width="7" height="7" rx="1"/><rect x="3" y="14" width="7" height="7" rx="1"/><rect x="14" y="14" width="7" height="7" rx="1"/></svg>}
  title="Arquitectura"
  description="Flujo offline-first, mapa de módulos, DI, hilos e invariantes."
/>

<NeonCard
  href="/torn-efficient/es/user-guide/status-tab/"
  icon={<svg width="48" height="48" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.5"><path d="M3 9l9-7 9 7v11a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z"/><polyline points="9 22 9 12 15 12 15 22"/></svg>}
  title="Guía de uso"
  description="Estado, tarjetas de un vistazo, guerra de facción, eventos, cadena y más."
/>

<NeonCard
  href="/torn-efficient/es/reference/api-client/"
  icon={<svg width="48" height="48" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.5"><circle cx="12" cy="12" r="10"/><line x1="2" y1="12" x2="22" y2="12"/><path d="M12 2a15.3 15.3 0 0 1 4 10 15.3 15.3 0 0 1-4 10 15.3 15.3 0 0 1-4-10 15.3 15.3 0 0 1 4-10z"/></svg>}
  title="Referencia"
  description="Cliente API, endpoints, almacenamiento, notificaciones, tema UI y glosario."
/>

<NeonCard
  href="/torn-efficient/es/development/local-setup/"
  icon={<svg width="48" height="48" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.5"><polyline points="16 18 22 12 16 6"/><polyline points="8 6 2 12 8 18"/></svg>}
  title="Desarrollo"
  description="Entorno local, pruebas, CI, flujo de publicación y convenciones de código."
/>

<NeonCard
  href="/torn-efficient/es/project/roadmap/"
  icon={<svg width="48" height="48" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.5"><path d="M13 2L3 14h9l-1 8 10-12h-9l1-8z"/></svg>}
  title="Proyecto"
  description="Hoja de ruta, ADRs, borrador de acciones, limitaciones, changelog y FAQ."
/>

import Hero from '../../components/Hero.astro';
import NeonCard from '../../components/NeonCard.astro';