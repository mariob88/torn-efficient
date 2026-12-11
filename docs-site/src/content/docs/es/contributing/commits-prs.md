---
title: 'Commits y PRs'
description: 'Conventional Commits, un cambio lógico por commit, y cómo es una buena PR.'
sidebar:
  label: 'Commits y PRs'
  order: 1
---

## Conventional Commits

Cada mensaje de commit empieza con un prefijo de tipo (AGENTS.md §2):

| Tipo | Se usa para | Ejemplo |
|------|---------|---------|
| `feat:` | Una nueva feature | `feat(status): show nerve bar on the status tab` |
| `fix:` | Un fix de bug | `fix(api): surface rate-limit errors instead of a generic network message` |
| `chore:` | Mantenimiento, tooling, build | `chore: bump kotlin to 2.1.0` |
| `docs:` | Documentación | `docs: add reference page for storage` |
| `refactor:` | Reestructuración que preserva el comportamiento | `refactor(status): split StatusScreen into sub-composables` |
| `test:` | Añadir o arreglar tests | `test(rate-governor): cover the coalescing path` |

Un scope opcional entre paréntesis está bien (`feat(notif): …`). El cuerpo debe decir el **porqué**, no el qué — el diff ya muestra el qué.

**Un cambio lógico por commit.** Si un fix y un refactor sin relación llegaron juntos, son dos commits (y normalmente dos PRs).

## Cómo es una buena PR

- **Pequeña y enfocada** — una preocupación por PR. Quien la revise debe poder leerla de arriba abajo en una sola sentada.
- **En verde antes de abrirla:** ejecutaste `./gradlew testDebugUnitTest lintDebug` localmente (AGENTS.md §3), y la comprobación en dispositivo pasó si tocaste UI o comportamiento en runtime.
- **Añadidos justificados.** Cualquier nueva dependencia, plugin o framework lleva un "por qué" claro en la descripción de la PR — igual que las subidas de versión del SDK o la toolchain.
- **Docs actualizadas en la misma PR** cuando cambió el workflow, la build, el tooling o el comportamiento visible para el usuario (AGENTS.md §5).
- **Rama destino:** `develop` (o `main` para hotfixes y releases) — ver [Flujo de ramas](/torn-efficient/es/contributing/git-flow/).

## La checklist

La checklist completa pre-fusión está en la siguiente página: [Checklist de PR](/torn-efficient/es/contributing/pr-checklist/).

---

**Relacionado**
- [Contribuir → Flujo de ramas](/torn-efficient/es/contributing/git-flow/)
- [Contribuir → Checklist de PR](/torn-efficient/es/contributing/pr-checklist/)
- [Desarrollo → Convenciones](/torn-efficient/es/development/conventions/)
