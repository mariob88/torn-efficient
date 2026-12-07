# Possible use cases

Candidate features for torn-efficient, extracted from [Torn PDA](https://github.com/Manuito83/torn-pda)
(feature list in its README + code in `lib/pages/`) and the Torn game itself.
**Nothing here is committed to** — this is the menu the owner picks from.
Constrains that apply to all of them: `docs/performance-pitfalls.md`.

Priorities: **P0** = must exist for the app to be useful; **P1** = strong differentiators;
**P2** = nice to have, later.

## Ratified scope (owner, 2026-11-30)

- **v0 (read-only):** all of P0 + from P1: **chaining targets** and **hospital/jail quick
  view**. No actions in v0 — API-possible actions researched for v2.
- **v1:** in-app browser (on-demand) + scoped userscript runtime — this unlocks actions
  *and* the community-script ecosystem (FFScouter V2, …). See the design in
  `possible-implementation.md` → "In-app web browser (v1) — design".
- UI: **Jetpack Compose**.

## P0 — core loop

| Use case | Notes | Torn PDA source |
|---|---|---|
| **Quick status** | Energy / nerve / health with regen countdowns, money, level/XP, next job finish, travel state. One screen, instant from cache. | Profile Overview |
| **Recent events feed** | What happened: attacks, muggings, hospital, messages — with timestamps (API `from` cursors). | Profile events |
| **Travel tracker** | Destination, arrival countdown, notification before arrival ("discreet" option for public places), quick "land" when ready. | Travel Notifications |
| **Local notifications** | Energy/nerve full, hospital release, jail release, race start, messages — all computed locally from cached state, no extra API spend. | Automatic Alerts |
| **Session/login** | Store the Torn API key securely (see `possible-implementation.md`), validate it, show account + key status. | (PDA uses account login) |

## P1 — daily-driver utilities

| Use case | Notes |
|---|---|
| **Chaining targets** | Maintain a target list (name, notes, order), current live chain position, skip/fail fast. *Watch API budget: the chain updates live — poll only while active.* |
| **Job & crime planner** | Current job/crime with time-to-benefit, next available; "best next action" hint. |
| **Hospital / jail quick view** | Status + release countdown + (if API allows) revive request / bail action, one tap. |
| **Inventory capacity at a glance** | Item capacity used/total, quick list of carried items; no full inventory browser. |
| **Friends quick list** | Names + last activity; tap to open web (or API message if available). Keep notes optional. |
| **Races countdown** | Next race, start time, registration status. |
| **Awards / achievements** | Recent awards, unclaimed notifications (read-only). |
| **Net worth** | Money + item value (cached prices) + real estate; simple, no live market scraping. |

## P2 — later, only if the core is fluid

| Use case | Notes |
|---|---|
| Foreign stock overview | Read-only prices + held shares; **do not** build the shared stock database / contribution flow. |
| Trade calculator | Local computation over item/share prices we already cache. |
| City items finder | Positions from cached data. |
| Faction war tools | **Implemented** — floating war window from the Faction card: score bars, both chains, two member columns and a player scout; live detail only while the window is open (see polling rule). |
| Home-screen widget | Status snapshot (energy/nerve/travel) on the launcher. |
| NPC loot alerts | Time-boxed, low-frequency checks only. |
| Stakeouts / spies | Read-only status + timers. |

## Deliberately NOT doing (and why)

| Idea (from Torn PDA) | Reason to exclude / re-scope |
|---|---|
| In-app *full* browser (tab stacks, PiP, kept-alive webviews) | PDA's always-on webview bill is a top slowness source (pitfall #3). **Re-scoped (v1):** single on-demand browser, destroyed when hidden — see `possible-implementation.md`. System browser remains the zero-cost fallback. |
| Userscript *manager* | Re-scoped (v1): a **minimal runtime** (import/enable, `PDA_httpGet/Post` + `GM_xmlhttpRequest` bridge, `@require`, document-start injection) — no script store, no background host, no isolated worlds. |
| Own cloud backend (alerts servers, stock sync, chat) | Extra hop, extra infra, third-party dependency (pitfall #5). We stay a thin client. |
| FFScooter / Loot Rangers *direct* integration | Not needed: the **FFScouter V2 userscript** already targets `ffscouter.com` and will run in our v1 runtime (it even detects PDA-style hosts via `window.PDA_httpGet/Post`, which we implement). |
| Full inventory / vault browser | Heavy UI, rarely the bottleneck of play. Capacity-at-a-glance covers 90 % of the need. |
| Firebase suite (auth, messaging, analytics, crashlytics…) | Startup/memory cost; a private single-device-first app doesn't need it. |

## Decisions recorded (owner, 2026-11-30)

1. P1 picks: **chaining targets** + **hospital/jail quick view** (rest deferred).
2. **v0 is read-only**; API-possible actions researched later (v2).
3. **Compose** for the UI.
4. Torn's anti-automation stance pushes the architecture toward the **hybrid option (C)**:
   on-demand in-app browser (v1) for actions + community scripts.

*Still open:* dark mode from day one (recommendation: yes — cheap with a proper Compose
theme setup).
