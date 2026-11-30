# Possible use cases

Candidate features for torn-efficient, extracted from [Torn PDA](https://github.com/Manuito83/torn-pda)
(feature list in its README + code in `lib/pages/`) and the Torn game itself.
**Nothing here is committed to** — this is the menu the owner picks from.
Constrains that apply to all of them: `docs/performance-pitfalls.md`.

Priorities: **P0** = must exist for the app to be useful; **P1** = strong differentiators;
**P2** = nice to have, later.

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
| Faction war tools | Live war stats *only while a war is active*; otherwise off (see polling rule). |
| Home-screen widget | Status snapshot (energy/nerve/travel) on the launcher. |
| NPC loot alerts | Time-boxed, low-frequency checks only. |
| Stakeouts / spies | Read-only status + timers. |

## Deliberately NOT doing (and why)

| Idea (from Torn PDA) | Reason to exclude |
|---|---|
| In-app full browser (tabs, stacks, PiP browser) | WebView is the #1 slowness/memory source we're avoiding (pitfall #3). The system browser is the escape hatch. |
| Userscripts system | JS injection into Torn pages = complexity + performance tail; conflicts with "fluid and light". |
| Own cloud backend (alerts servers, stock sync, FFScooter, chat) | Extra hop, extra infra, third-party dependency (pitfall #5). We stay a thin client. |
| FFScooter / Loot Rangers integrations | Third-party services; not core to playing Torn. |
| Full inventory / vault browser | Heavy UI, rarely the bottleneck of play. Capacity-at-a-glance covers 90 % of the need. |
| Firebase suite (auth, messaging, analytics, crashlytics…) | Startup/memory cost; a private single-device-first app doesn't need it. |

## Open questions for the owner

1. Which P1 features matter most for *your* playstyle?
2. Actions (land, revive, register) vs read-only: how far do we go on actions in v0?
3. Dark mode from day one, or after core? (Recommend: theme from day one, it's cheap with a proper theme setup.)
