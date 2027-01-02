---
title: 'Status & disclaimer'
description: 'Current project status, legal disclaimer, and support information.'
sidebar:
  label: 'Status & disclaimer'
  order: 2
---

## Project status

**Version**: 0.x (pre-1.0)
**State**: Stable core — six tabs working, read-only API consumption
**Next milestone**: Actions & on-demand browser (v1)

| Area | Status |
|------|--------|
| Status tab | ✅ Complete |
| Faction war | ✅ Complete |
| Events & forums | ✅ Complete |
| Auctions (read-only) | ✅ Complete |
| Chain | ✅ Complete |
| Market (read-only) | ✅ Complete |
| Account & security | ✅ Complete |
| Notifications | ✅ Complete |
| Appearance | ✅ Follows the system theme (no in-app toggle yet) |
| Actions / browser | 📋 Design draft |
| Userscript runtime | 📋 Planned (post-v1) |

## Legal disclaimer

> **torn-efficient is an unofficial fan project.**
>
> It is not affiliated with, endorsed by, or connected to **Torn** or **M. M. G. (Multiplayer Massive Gaming)**.
>
> - **"Torn"** and related marks are trademarks of their respective owners.
> - This app uses the **official Torn API** under its [Terms of Service](https://api.torn.com/tos/).
> - Your **API key never leaves your device**. It is stored in `EncryptedSharedPreferences` backed by the Android Keystore.
> - No analytics, no crash reporting, no backend, no third-party data collection. The one opt-in third-party call (FFScouter battle-stat estimates) uses a separate FFScouter key you register yourself, and can be switched off; see [ADR-009](/torn-efficient/project/decisions/adr-009-third-party-estimates/).

## API compliance

- Read-only consumer (0 write endpoints in OpenAPI 6.23.0)
- Rate limit respected: ≤ 30 calls/minute via `RateGovernor`
- User-Agent identifies the app: `torn-efficient/<version>`
- No concurrent connections beyond the governed pool

## Support

- **Issues**: [GitHub Issues](https://github.com/mariob88/torn-efficient/issues)
- **Discussions**: [GitHub Discussions](https://github.com/mariob88/torn-efficient/discussions)

## License

torn-efficient is open-source software released under the **GNU General Public License v3.0 or later** ([LICENSE](https://github.com/mariob88/torn-efficient/blob/main/LICENSE)). You are free to use, study, modify and redistribute it — including commercially — provided that any derivative work you distribute stays under the GPL-3.0-or-later license (see [§2](https://www.gnu.org/licenses/gpl-3.0.html#section-2) of the license).

---

**Related**

- [What is torn-efficient?](/torn-efficient/introduction/what-is-torn-efficient/)
- [Project → Roadmap & scope](/torn-efficient/project/roadmap/)
- [Architecture → Overview](/torn-efficient/architecture/overview/)