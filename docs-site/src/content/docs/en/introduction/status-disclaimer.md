---
title: 'Status & disclaimer'
description: 'Current project status, legal disclaimer, and support information.'
sidebar:
  label: 'Status & disclaimer'
  order: 2
---

## Project status

**Version**: 0.x (pre-1.0)
**State**: Stable core — four tabs working, read-only API consumption
**Next milestone**: Actions & on-demand browser (v1)

| Area | Status |
|------|--------|
| Status tab | ✅ Complete |
| Faction war | ✅ Complete |
| Events & forums | ✅ Complete |
| Chain | 🔄 Redesign in progress |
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
> - No analytics, no crash reporting, no backend, no third-party data collection.

## API compliance

- Read-only consumer (0 write endpoints in OpenAPI 6.23.0)
- Rate limit respected: ≤ 15 calls/minute via `RateGovernor`
- User-Agent identifies the app: `torn-efficient/<version>`
- No concurrent connections beyond the governed pool

## Support

- **Issues**: [GitHub Issues](https://github.com/mariob88/torn-efficient/issues)
- **Discussions**: [GitHub Discussions](https://github.com/mariob88/torn-efficient/discussions)
- **Security**: See [`security.md`](https://github.com/mariob88/torn-efficient/blob/main/security.md) in the repository root

## License

No license file is currently present in the repository. The source is visible for transparency and contribution, but does not grant redistribution rights until a license is chosen.

---

**Related**

- [What is torn-efficient?](/torn-efficient/introduction/what-is-torn-efficient/)
- [Project → Known limitations](/torn-efficient/project/limitations/)
- [Architecture → Invariants](/torn-efficient/architecture/invariants/)