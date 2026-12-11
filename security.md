# Security Assessment — torn-efficient

| Field | Value |
|---|---|
| Document version | 1.1 |
| Assessment date | 2026-12-08 |
| Commit assessed | `f2e696e` (`develop`) |
| Remediation status | Updated 2026-12-09 on branch `fix/security-hardening` |
| Application | torn-efficient `0.1.0` (`com.torn.efficient`) |
| Platform | Android, `minSdk 24`, `targetSdk 35`, `compileSdk 35` |
| Assessment type | Static source review (white-box), architecture and threat-model review |
| Overall risk | **Low–Medium** |
| Findings | **2 Medium, 9 Low, 7 Informational, 1 future design risk** |
| Remediation | **16 resolved, 1 partial, 0 open, 1 accepted, 1 future design risk** |

> **Remediation status legend.** Each finding in [§4](#4-findings) carries a
> **Status** line: ✅ **Resolved** (fix committed on `fix/security-hardening`),
> ⚠️ **Partial** (some remediation committed, some pending), ❌ **Open** (not yet
> addressed), ➖ **Accepted** (risk accepted, no change) or ➖ **Future** (design
> risk not present in the current code). The finding *descriptions* below still
> describe the state at the assessed commit `f2e696e`; the Status line records
> what has since changed.

> This is a point-in-time static review. It is **not** a penetration test and does not
> include dynamic instrumentation, on-device exploitation, fuzzing, or a full
> third-party dependency CVE scan with an SCA tool. See
> [§12 Limitations](#12-limitations-and-out-of-scope).

---

## Table of contents

1. [Executive summary](#1-executive-summary)
2. [Scope and methodology](#2-scope-and-methodology)
3. [Assets and threat model](#3-assets-and-threat-model)
4. [Findings](#4-findings)
5. [Positive controls](#5-positive-controls)
6. [Android platform review](#6-android-platform-review)
7. [Data storage and privacy review](#7-data-storage-and-privacy-review)
8. [Network and cryptography review](#8-network-and-cryptography-review)
9. [Dependency and supply-chain review](#9-dependency-and-supply-chain-review)
10. [Future WebView and userscript threat model](#10-future-webview-and-userscript-threat-model)
11. [Prioritized remediation roadmap](#11-prioritized-remediation-roadmap)
12. [Limitations and out-of-scope](#12-limitations-and-out-of-scope)
13. [Appendix](#13-appendix)

---

## 1. Executive summary

`torn-efficient` is a native Jetpack Compose Android client for the Torn browser
game. Version 0 is deliberately read-only: it caches a status snapshot, an events
feed, and local chaining targets, and refreshes them through the Torn API using a
user-supplied API key. There is no in-app browser, no userscript runtime, no
account actions, and no third-party analytics or crash reporting.

The security posture of the shipped code is **good for a v0 personal client**.
The most important secret — the Torn API key — is stored with
`EncryptedSharedPreferences` under an Android Keystore master key, excluded from
cloud backup and device transfer, never written to Room, WorkManager input data,
logs, or source control. The app defines exactly one exported component (the
launcher activity) and one non-exported receiver, uses HTTPS only, does not
override TLS trust, and does not log HTTP traffic. There are no hardcoded
credentials in the tracked tree.

I found **no Critical or High severity vulnerabilities**. The two Medium findings
are (1) the API key is carried in the URL query string, which is a latent
secret-disclosure path if logging or crash reporting is ever added, and (2) the
Android backup configuration includes the Room database and plain preferences,
which exposes cached game data and user notes to backup/restore. The remaining
items are hardening gaps: no certificate pinning, old dependencies, no release
signing configuration, an unencrypted cache database, a bare forum HTTP client,
lock-screen notification disclosure, an unmasked key-entry field, supply-chain
hardening, and failure to purge cached data when the key is removed.

### 1.1 Risk distribution

| Severity | Count | Meaning |
|---|---:|---|
| Critical | 0 | Account compromise or key exfiltration with no meaningful precondition |
| High | 0 | Realistic credential disclosure or code execution |
| Medium | 2 | Sensitive-data exposure or defense-in-depth gap with meaningful impact |
| Low | 9 | Hardening gap, limited impact or significant preconditions |
| Informational | 7 | Quality/best-practice observation, no direct security impact |
| Design risk | 1 | Not present today; would be High if the documented v1 design is implemented as written |

### 1.2 Top priorities

1. **SEC-01 — API key in URL query string.** Verify whether Torn v2 accepts
   `Authorization: ApiKey <key>`; if it does, switch. Otherwise add redaction and a
   regression test so the key cannot reach logs or crash reports.
2. **SEC-02 — Backup includes sensitive app data.** Set `allowBackup="false"` or
   exclude `torn.db` and the non-secret preference files, not just the key file.
3. **SEC-04 — Outdated security/network dependencies.** Upgrade
   `security-crypto`, Ktor, and OkHttp, and add an SCA/dependency-review gate.
4. **SEC-09 — Unmasked key entry.** Mask the input, disable autofill/IME learning,
   and consider `FLAG_SECURE` on the Account screen.
5. **SEC-11 — Removing the key leaves cached data.** Clear Room, cancel refresh
   work, and reset notification state when the user disconnects.

> **Remediation status (2026-12-09).** All five priorities above have since been
> addressed on `fix/security-hardening`: SEC-01, SEC-02, SEC-09, and SEC-11 are
> fully resolved, and SEC-04 is partially resolved (Ktor/OkHttp upgrades remain).
> Per-finding status is recorded in a **Status** line in [§4](#4-findings) and in
> the Status columns of the [§4.1](#41-summary) and
> [§11](#11-prioritized-remediation-roadmap) tables.

### 1.3 What is already strong

- No WebView, JavaScript bridge, reflection, dynamic code loading, `Runtime.exec`,
  external storage, or clipboard access anywhere in `app/src/main`.
- API key encrypted at rest with an Android Keystore-backed AES-256 key, with a
  self-healing reset and an explicit in-memory fallback when the Keystore is
  unusable.
- Key file excluded from both cloud backup and device-to-device transfer.
- Key never placed in Room, WorkManager `Data`, `Log`, `println`, or source.
- One exported app component, launcher-only, with no deep links or intent extras.
- HTTPS-only endpoint, cleartext disabled by `targetSdk 35`, no custom trust
  manager, no HTTP logging interceptor, no analytics/crash SDK.
- All `PendingIntent`s use `FLAG_IMMUTABLE`.
- Conservative client-side rate governor (15 calls/minute vs Torn's 100/minute).
- Release build has R8 minification enabled.
- Unit tests use fake API keys only.

---

## 2. Scope and methodology

### 2.1 In scope

- All 68 Kotlin source files under `app/src/main/kotlin/com/torn/efficient/`.
- `app/src/main/AndroidManifest.xml`.
- Backup and data-extraction rules under `app/src/main/res/xml/`.
- Gradle build files: root `build.gradle.kts`, `app/build.gradle.kts`,
  `gradle/libs.versions.toml`, `gradle/wrapper/gradle-wrapper.properties`,
  `app/proguard-rules.pro`.
- CI workflows under `.github/workflows/`.
- Security-relevant design docs: the "Decisions (ADR)" and "Roadmap & scope" pages on the
  docs site, `docs/performance-pitfalls.md`, `README.md`.
- Unit tests under `app/src/test/` for hardcoded credentials and key handling.

### 2.2 Out of scope

- The Torn API server, Android OS, device firmware, and the user's network.
- Dynamic/runtime testing, traffic interception, fuzzing, and APK reverse
  engineering.
- Full source review of third-party libraries. Dependency versions and known
  advisories were reviewed, but no SCA tool was run.
- Exhaustive Git history secret scanning. The tracked tree was scanned; history
  was not replayed commit by commit.
- Features documented for v1/v2 but not implemented (threat-modeled in §10).

### 2.3 Methodology

The review combined:

1. **Manual source review** of every main-source file, following the API key from
   input (`SessionScreen`) through storage (`SecureKeyStore`,
   `SettingsRepository`) and use (`TornApiV2`, `TornRequester`, `ServiceContainer`).
2. **Pattern searches** for dangerous Android APIs: `WebView`,
   `addJavascriptInterface`, `evaluateJavascript`, `loadUrl`, reflection,
   `DexClassLoader`, `Runtime.exec`, `ProcessBuilder`, file output, external
   storage, clipboard, `TrustManager`, `HostnameVerifier`, `HttpURLConnection`,
   sockets, and logging.
3. **Manifest and resource analysis**: permissions, exported components, intent
   filters, backup rules, network security configuration, debuggable/minify flags.
4. **Dependency review** against upstream release metadata and public advisories
   for Tink, Ktor, OkHttp, and `androidx.security`.
5. **Threat modeling** of the current architecture and of the documented v1
   WebView/userscript design.
6. **Control mapping** against OWASP MASVS categories (STORAGE, CRYPTO, NETWORK,
   PLATFORM, PRIVACY, RESILIENCE) and relevant MASTG checks.

### 2.4 Severity rubric

| Severity | Definition |
|---|---|
| **Critical** | Remote, unauthenticated compromise of the Torn account or API key, or arbitrary code execution, with no meaningful precondition. |
| **High** | Realistic credential/key disclosure or code execution with minimal preconditions. |
| **Medium** | Sensitive-data exposure, or a defense-in-depth gap with meaningful impact, where exploitation needs local access, backup access, or a future feature. |
| **Low** | Hardening gap with limited impact or significant preconditions. |
| **Informational** | Best-practice or correctness observation with no direct security impact. |

CVSS scores are intentionally not assigned: exploitability depends heavily on
device configuration (root, backup account, lock-screen settings) and on whether
future features are added. Each finding states impact and likelihood in prose.

### 2.5 Limitations

- Static review only; no on-device verification of the findings.
- Dependency CVE review is manual and not exhaustive; run an SCA tool before
  release.
- The assessment assumes a non-rooted device with a trusted OS and TLS PKI.
- Absence of a finding is not proof of absence of a vulnerability.

---

## 3. Assets and threat model

### 3.1 Assets

| Asset | Sensitivity | Where it lives |
|---|---|---|
| Torn API key | **High** — grants read access to the player's Torn data; a full-access key is valuable and can be abused | `EncryptedSharedPreferences` (`torn_secure_prefs`), Android Keystore master key |
| Account and game state | Medium — money, battle stats, faction/war data, job/education, cooldowns | Room `torn.db`, `status` table |
| Events feed | Medium — recent game events, potentially personal | Room `torn.db`, `events` table (30-day retention) |
| Chain targets and notes | Medium — player names and free-text notes | Room `torn.db`, `chain_targets` table |
| Notification content | Low–Medium — energy/nerve values, travel destination, timer labels | Android notification shade / lock screen |
| App integrity and availability | Medium — a tampered build could exfiltrate the key | APK signing, release pipeline |

### 3.2 Trust boundaries

1. **App sandbox ↔ other apps.** Protected by Android UID isolation; the app
   exposes only `MainActivity` (launcher) and a non-exported `TimerReceiver`.
2. **App ↔ Android Keystore.** The master key never leaves the Keystore; the
   encrypted prefs file is useless without it.
3. **App ↔ `api.torn.com`.** HTTPS with platform trust anchors; the API key is
   sent on every request.
4. **App ↔ cloud backup / device transfer.** Governed by `allowBackup` and the
   backup/data-extraction rules.
5. **App ↔ notification shade / lock screen.** Notification visibility settings
   decide what a shoulder-surfer or locked device can see.
6. **App ↔ WorkManager / AlarmManager.** Background refresh and exact alarms are
   local, explicit, and use immutable `PendingIntent`s.
7. **Future: WebView ↔ native bridge.** Not present today; the documented v1
   design would create a new, high-risk boundary (§10).

### 3.3 Attacker profiles

| Attacker | Capability | Relevant findings |
|---|---|---|
| Malicious app on the same device | Invoke exported components, post overlays, read notifications, observe clipboard (with Android restrictions) | SEC-08, SEC-09, SEC-18 |
| Local attacker with physical access | Unlock the device, install a screen recorder, read notifications | SEC-08, SEC-09 |
| Local attacker with root/forensics | Read app-private files, hook TLS, bypass Keystore protections | SEC-01, SEC-02, SEC-06 |
| Backup attacker | Access the user's cloud backup account or a device-transfer target | SEC-02, SEC-06, SEC-11 |
| Network attacker | Intercept traffic only if a trusted CA is installed or TLS is broken | SEC-01, SEC-03 |
| Supply-chain attacker | Compromise a dependency, Gradle distribution, or CI action | SEC-04, SEC-05, SEC-10 |
| Future malicious userscript | Run arbitrary JS in the planned WebView and call a native bridge | SEC-19 |

### 3.4 Assumptions

- The device is not rooted and the OS enforces app sandboxing.
- The user's lock screen and cloud backup account are not already compromised.
- TLS to `api.torn.com` is terminated by Torn and the platform trust store is
  intact.
- Torn's API enforces its own access controls and rate limits.
- The API key's access level is the minimum the user needs, as recommended by
  Torn.

---

## 4. Findings

### 4.1 Summary

| ID | Severity | CWE | Finding | Status |
|---|---|---|---|---|
| SEC-01 | **Medium** | CWE-598, CWE-532 | API key is sent in the URL query string; Ktor timeout exceptions embed the full URL, creating a latent log/crash leak | ✅ Resolved |
| SEC-02 | **Medium** | CWE-530 | `allowBackup="true"` backs up the Room database and plain preferences; only the encrypted key file is excluded | ✅ Resolved |
| SEC-03 | Low | CWE-295 | No network security config or certificate pinning; TLS relies solely on platform trust anchors | ✅ Resolved |
| SEC-04 | Low | CWE-1104, CWE-1395 | Security/network dependencies are old and there is no SCA gate in CI | ⚠️ Partial |
| SEC-05 | Low | CWE-347 | Release build has no signing configuration; update authenticity depends on out-of-band signing | ✅ Resolved |
| SEC-06 | Low | CWE-312 | Room database is unencrypted at rest | ✅ Resolved |
| SEC-07 | Low | CWE-400 | Forum HTTP client has no explicit timeout/User-Agent/JSON policy and differs from the main client | ✅ Resolved |
| SEC-08 | Low | CWE-359 | Notifications expose game state on non-secure lock screens | ✅ Resolved |
| SEC-09 | Low | CWE-549 | API key entry is a plain text field with no password masking, autofill/IME hardening, or `FLAG_SECURE` | ✅ Resolved |
| SEC-10 | Low | CWE-1357 | Supply-chain hardening: Gradle wrapper has no SHA-256, Actions are not pinned to SHAs, and CI has no `permissions:` or dependency/secret scan | ✅ Resolved |
| SEC-11 | Low | CWE-212 | Removing the API key does not purge cached status, events, or chain targets | ✅ Resolved |
| SEC-12 | Info | CWE-209 | Raw exception messages are surfaced to the UI | ✅ Resolved |
| SEC-13 | Info | CWE-200 | Masked key reveals its length | ✅ Resolved |
| SEC-14 | Info | CWE-272 | Unused permission and unused dependencies expand surface | ✅ Resolved |
| SEC-15 | Info | N/A (policy) | `USE_EXACT_ALARM` is Play-policy sensitive | ✅ Resolved |
| SEC-16 | Info | CWE-684 | Torn API error-code mapping is inconsistent and partly incorrect | ✅ Resolved |
| SEC-17 | Info | N/A (availability) | `fallbackToDestructiveMigration` can silently wipe cached data | ✅ Resolved |
| SEC-18 | Info | CWE-926 | `MainActivity` is exported (launcher-only; accepted risk) | ➖ Accepted |
| SEC-19 | Design risk | CWE-749, CWE-79 | The documented v1 WebView/userscript design would be High risk if implemented as written | ➖ Future |

---

### SEC-01 — API key transmitted in the URL query string

**Status:** ✅ Resolved — `d6cc8d5`. URL construction centralized in `TornUrl`; transport exceptions wrapped via `redactCause()`; regression tests assert the key never appears in the exception chain. The key still travels in the query string (Torn v2 documents `?key=`), so redaction is the active control.

**Severity:** Medium  
**CWE:** CWE-598 (Use of GET Request Method With Sensitive Query Strings), CWE-532 (Insertion of Sensitive Information into Log File)  
**Location:** `core/api/TornApiV2.kt:264-270`, `core/api/TornRequester.kt:29-35`, `core/api/TornApiV2.kt:304-309`, `core/api/TornRequester.kt:74-79`

**Description.** Both HTTP clients add the API key as a query parameter:

```kotlin
client.get("https://api.torn.com/v2/$path") {
    parameter("key", key)
    // ...
}
```

The key therefore appears in the full request URL. Ktor's
`HttpRequestTimeoutException` message contains the URL, including query
parameters:

```
Request timeout has expired [url=https://api.torn.com/v2/user?key=..., request_timeout=... ms]
```

`TornApiV2.toNetworkException()` and `TornRequester.toNetworkException()` wrap
the original exception as the `cause` of a generic `NetworkException`. The app
does not currently log that cause, surface it in the UI (the view models map
`NetworkException` to a fixed string), or use a crash-reporting SDK. The leak is
therefore **latent**, not currently exploitable. It becomes real the moment:

- an HTTP logging interceptor/plugin is added,
- a crash reporter or telemetry SDK is integrated,
- a `Log`/`println` call prints a request URL or an exception chain,
- an uncaught exception reaches `logcat` through Android's default handler,
- a proxy or middlebox logs full URLs.

**Impact.** Disclosure of a Torn API key. Depending on the key's access level,
this can expose the player's data, faction data, money/items, and possibly enable
read-only reconnaissance of the account. Torn treats API keys as secrets and
recommends custom, least-privilege keys.

**Likelihood.** Low today; Medium if logging or crash reporting is added without
redaction. The key is sent to Torn over TLS, so a passive network attacker cannot
read it.

**Remediation.**

1. **Preferred:** verify whether Torn API v2 accepts the header
   `Authorization: ApiKey <key>` (community clients use it; the official API page
   currently documents `?key=`, so confirm against the official v2 Swagger before
   shipping). If supported, send the key in the header in both clients and remove
   the query parameter.
2. **If the query parameter must stay:** centralize URL construction and add a
   `redactUrl()` helper that replaces the `key` value with `REDACTED`. Never log
   raw URLs. Strip or sanitize causes when wrapping exceptions.
3. Add a unit test with Ktor `MockEngine` that throws a timeout and asserts that
   `key=` does not appear anywhere in the exception chain (`message`, `cause`,
   `suppressed`).
4. If crash reporting is ever added, enable its URL/HTTP redaction and test it
   with a staging key.

**Verification.** `grep -rn 'parameter("key"' app/src/main`; inspect
`Throwable` messages in unit tests; run a debug build with a fake key and confirm
`logcat` contains no `key=` after a forced timeout.

**References.** Torn API documentation (`https://www.torn.com/api.html`), CWE-598,
CWE-532, Ktor `HttpRequestTimeoutException` source.

---

### SEC-02 — Backup includes sensitive app data

**Status:** ✅ Resolved — `917daba`. `allowBackup="false"` set and `fullBackupContent`/`dataExtractionRules` removed; the backup rule files are retained as documentation only.

**Severity:** Medium  
**CWE:** CWE-530 (Exposure of Backup File to an Unauthorized Control Sphere)  
**Location:** `app/src/main/AndroidManifest.xml:17-19`,
`app/src/main/res/xml/backup_rules.xml:9`,
`app/src/main/res/xml/data_extraction_rules.xml:9,12`,
`core/data/db/TornDatabase.kt:25`

**Description.** The application declares `android:allowBackup="true"`. The backup
and data-extraction rules exclude only the encrypted key file:

```xml
<exclude domain="sharedpref" path="torn_secure_prefs.xml" />
```

Everything else is included by default:

- **Room `torn.db`**: player ID/name, money, battle stats, job/work stats, faction
  and war data, bank investment, Hall of Fame positions, events (30-day
  retention), chain target names and free-text notes.
- **`torn_settings`**: key validity boolean and last-validation timestamp.
- **`torn_notif`**: energy/nerve/travel transition flags.
- WorkManager's own database and any other app-private files not explicitly
  excluded.

**Impact.** The cached game state and user notes can be restored onto another
device or read by anyone with access to the user's cloud backup account. Cloud
backup is encrypted in transit and at rest by the platform, but it is still a copy
outside the app sandbox, accessible to account compromise and to forensic
restoration. On older Android versions (before the Android 12 changes) `adb
backup` may also produce a local copy on an unlocked/rooted device.

The API key itself is **not** exposed: its prefs file is correctly excluded and
its ciphertext is useless without the device Keystore key. This finding is about
the remaining data, not the secret.

**Likelihood.** Medium for privacy exposure; requires backup-account access or a
restored/forensic device.

**Remediation.**

- **Simplest and recommended for a private app:** set `android:allowBackup="false"`
  and remove the `fullBackupContent`/`dataExtractionRules` manifest attributes
  (the rule files may stay as documentation). This eliminates cloud backup and
  device-transfer of all app data.
- **If backup must remain enabled:** add explicit excludes for:
  - `domain="database" path="torn.db"`, plus `torn.db-shm`, `torn.db-wal`;
  - `domain="sharedpref" path="torn_settings.xml"`;
  - `domain="sharedpref" path="torn_notif.xml"`;
  - any WorkManager database if it holds sensitive state.
  Keep `backup_rules.xml` (Android 11 and below) and
  `data_extraction_rules.xml` (Android 12+) in sync.
- Add a lint/CI check for `AllowBackup` and review the merged manifest in CI.

**Verification.** `./gradlew lintDebug` (Android lint's `AllowBackup` check);
inspect `app/build/intermediates/merged_manifest/debug/AndroidManifest.xml`;
attempt `adb backup` on an older/rooted test device; restore to a second device
and confirm the database is absent.

**References.** Android Auto Backup and data-extraction rules documentation;
OWASP MASVS-STORAGE-2, MASVS-PRIVACY.

---

### SEC-03 — No network security config or certificate pinning

**Status:** ✅ Resolved — `c137af8`. `res/xml/network_security_config.xml` added (cleartext disabled, system-only trust anchors) and referenced from the manifest. Certificate pinning is deliberately deferred until OkHttp is upgraded past CVE-2026-129482 (see SEC-04).

**Severity:** Low  
**CWE:** CWE-295 (Improper Certificate Validation)  
**Location:** no `app/src/main/res/xml/network_security_config.xml`;
`core/api/TornApiV2.kt:267`, `core/api/TornRequester.kt:32`

**Description.** The app has no `android:networkSecurityConfig` and no
`CertificatePinner`, custom `TrustManager`, `SSLContext`, or `HostnameVerifier`.
It relies entirely on the platform trust store and OkHttp's default TLS
validation. Because `targetSdk = 35`, user-installed CAs are **not** trusted by
default (that changed for apps targeting API 24+), which is a meaningful
baseline.

**Impact.** An attacker who can install a system-trusted CA (rooted device, MDM,
compromised OEM, or a device whose system store is writable) can intercept HTTPS
and read the API key, because it is in the URL. Pinning would raise the bar but
also introduces operational risk (certificate rotation, backup pins, app update
distribution).

**Likelihood.** Low on a stock, non-rooted device. Medium on a rooted or
enterprise-managed device.

**Remediation.**

1. Add `res/xml/network_security_config.xml` with explicit
   `cleartextTrafficPermitted="false"` and system-only trust anchors, and
   reference it from the manifest. This documents the intent and protects against
   accidental future cleartext.
2. If pinning is desired, **upgrade OkHttp first**: CVE-2026-129482 describes a
   `CertificatePinner` bypass via trailing-dot hostnames in OkHttp through 5.5.1.
   Then use `CertificatePinner` with at least one backup pin and a rotation plan.
3. Do not pin without an update path; an expired pin bricks the app.
4. Consider pinning only the `api.torn.com` host and only if the app is
   distributed outside Play with a controlled update channel.

**Verification.** `apkanalyzer manifest print app-debug.apk`; run a lab
`mitmproxy` with a user CA (should fail on a non-rooted device) and with a system
CA (should be blocked if pinning is added); test pin rotation.

**References.** Android Network Security Configuration; OWASP MASVS-NETWORK-1/2;
CVE-2026-129482.

---

### SEC-04 — Outdated security/network dependencies and no SCA gate

**Status:** ⚠️ Partial — `141414a`. `security-crypto` → 1.1.0 stable, a `tink-android` 1.24.0 constraint, dependency locking, the `dependency-review-action` SCA gate, and Dependabot are in place. **Still open:** Ktor is 3.0.3 and OkHttp 4.12.0 (remediation asked for Ktor 3.6.x / OkHttp 5.x); the SCA gate now covers them.

**Severity:** Low  
**CWE:** CWE-1104 (Use of Unmaintained Third Party Components), CWE-1395
(Dependency on Vulnerable Third-Party Component)  
**Location:** `gradle/libs.versions.toml:2-16`, `app/build.gradle.kts:56-90`,
`.github/workflows/ci.yml`

**Description.** The project pins older versions of security- and
network-relevant libraries, and CI runs only unit tests, lint, and a debug
assembly. There is no dependency-review or SCA step.

| Dependency | Current | Latest reviewed | Notes |
|---|---|---|---|
| `androidx.security:security-crypto` | `1.1.0-alpha06` | `1.1.0` stable | Alpha build of the key-storage library; stable release exists |
| `com.google.crypto.tink:tink-android` (transitive) | `1.8.0` | `1.24.0` | `security-crypto` 1.1.0 still pins 1.8.0 at runtime |
| `io.ktor` | `3.0.3` | `3.6.x` | Several 2025–2026 CVEs, mostly server/CIO/cache-specific |
| `com.squareup.okhttp3:okhttp` (transitive) | `4.12.0` | `5.x` | CVE-2026-129482 affects `CertificatePinner` through 5.5.1 |
| `com.google.code.gson:gson` (transitive) | `2.8.9` | newer | CVE-2022-25647 is fixed in 2.8.9; no known issue here |

**CVE applicability (important).** No directly exploitable CVE was identified for
the current code:

- **Tink 1.8.0 / CVE-2026-15432** (non-constant-time `ChunkedMacVerification`):
  `EncryptedSharedPreferences` uses AEAD (AES-256-GCM) and deterministic AEAD
  (AES-256-SIV), not `ChunkedMacVerification`. The vulnerable code is packaged but
  not reachable through the APIs used here. Upgrade anyway.
- **Ktor 3.0.3 / CVE-2025-29904** (HTTP request smuggling): server-side Ktor, not
  the OkHttp client engine.
- **Ktor 3.0.3 / CVE-2026-142045** (shared client cache cross-user disclosure):
  the app does not use Ktor's client cache plugin.
- **Ktor 3.0.3 / CVE-2026-133255** (CIO engine DoS): the app uses the OkHttp
  engine, not CIO. **CVE-2026-142046** is a further Ktor advisory whose
  applicability to this client was not established.
- **OkHttp 4.12.0 / CVE-2026-129482** (`CertificatePinner` trailing-dot bypass):
  the app does not use `CertificatePinner`. If pinning is added (SEC-03), upgrade
  first.

**Impact.** Latent. Old dependencies increase the chance that a future feature
(pinning, caching, WebView, session handling) activates a vulnerable path, and
the absence of SCA means new advisories go unnoticed.

**Remediation.**

1. Upgrade `security-crypto` to `1.1.0` (stable). Test the Keystore self-healing
   and in-memory fallback paths after the upgrade.
2. Evaluate an explicit `tink-android` 1.24.0 constraint. Because
   `security-crypto` 1.1.0 still declares 1.8.0 at runtime, a Gradle constraint or
   `resolutionStrategy` is needed; test compatibility thoroughly before shipping.
3. Upgrade Ktor to the latest 3.6.x and OkHttp to the latest 5.x in dedicated
   PRs with the full test suite. Do not combine with feature work.
4. Add Dependabot or Renovate for Gradle and GitHub Actions, plus
   `dependency-review-action` on pull requests.
5. Re-run an SCA tool (OSV-Scanner, Dependency-Check, or Snyk) before release.

**Verification.** `./gradlew :app:dependencies`; compare against the advisory
database; run `./gradlew testDebugUnitTest lintDebug` after each upgrade; test
key save/read/clear on a real device after the `security-crypto` upgrade.

**References.** NVD/OSV/GHSA entries for the CVEs above; AndroidX Security release
notes.

---

### SEC-05 — Unsigned release build

**Status:** ✅ Resolved — `e307cec`. Release signing configured from env vars / `keystore.properties`; the release workflow refuses to ship an unsigned or debug-signed APK. See `docs/release-signing.md`.

**Severity:** Low  
**CWE:** CWE-347 (Improper Verification of Cryptographic Signature)  
**Location:** `app/build.gradle.kts:21-29`

**Description.** The `release` build type enables minification but declares no
`signingConfig`. There is no keystore in the repository (correctly gitignored),
and no documented release-signing process. A release APK/AAB produced by the
current build is unsigned and cannot be installed or updated as a trusted app
without out-of-band signing.

**Impact.** If the app is distributed, update authenticity depends entirely on
whoever signs it. An unsigned or inconsistently signed artifact creates a
supply-chain and update-integrity gap; a malicious re-signed build could be
installed over the legitimate one if users are not careful.

**Likelihood.** Process-dependent; not a runtime vulnerability.

**Remediation.**

- Configure release signing through environment variables or a keystore outside
  the repository (never commit it). Document the process in `README.md`.
- Use Play App Signing if the app is distributed via Google Play.
- Publish SHA-256 fingerprints of release certificates so users can verify
  sideloaded builds.
- Keep `.gitignore` rules for `*.keystore`, `*.jks`, `/release`, and `/debug`.
- Add a CI release job that fails if the APK is unsigned or signed with the debug
  key.

**Verification.** `apksigner verify --print-certs app-release.apk`; confirm the
certificate is the expected release certificate, not the Android debug key.

**References.** Android app signing documentation; OWASP MASVS-RESILIENCE.

---

### SEC-06 — Room database unencrypted at rest

**Status:** ✅ Resolved (mitigation accepted) — `SEC-02` excludes the database from backup; `SEC-11` deletes local data on key removal; the API key is in EncryptedSharedPreferences (SEC-13), not in Room. SQLCipher was considered but not adopted: the data is game-state only (no credentials), Android FBE provides at-rest protection on modern devices, and adding a native crypto dependency violates the project's "fluid and light" constraint (AGENTS.md §4). The residual risk (rooted/forensic read of app-private files) is accepted for this personal/client app.

**Severity:** Low  
**CWE:** CWE-312 (Cleartext Storage of Sensitive Information)  
**Location:** `core/data/db/TornDatabase.kt:25`,
`core/data/db/Entities.kt:8-95`, `core/data/db/EventEntity.kt:8-13`,
`core/data/db/ChainEntities.kt:8-21`

**Description.** `torn.db` is a standard Room/SQLite database with no encryption.
It stores the status snapshot (player ID/name, money, battle stats, job/work
stats, faction/war, bank, Hall of Fame), events, and chain targets/notes.

**Impact.** On a non-rooted device, Android's app sandbox protects the file from
other apps. On a rooted device, a forensic image, or a restored backup (SEC-02),
the data is readable in plaintext. The data is game state, not credentials, but
it can reveal the player's wealth, stats, faction, and notes.

**Likelihood.** Low on a stock device; Medium with root/forensics/backup access.

**Remediation.**

- Rely on Android file-based encryption (FBE) for at-rest protection on modern
  devices, and **exclude the database from backup** (SEC-02).
- If the threat model includes rooted/forensic attackers, use SQLCipher or
  encrypt only the sensitive columns/notes. That adds a dependency and key
  management; justify it in the PR per `AGENTS.md` §4.
- Consider not persisting free-text notes, or clearly labeling them as local-only.
- Add a "delete local data" action (SEC-11).

**Verification.** On a debuggable build:
`adb shell run-as com.torn.efficient ls -l databases` and
`adb shell run-as com.torn.efficient cat databases/torn.db > /tmp/torn.db`;
inspect with `sqlite3`. Confirm the database is excluded from backup after the
SEC-02 fix.

**References.** OWASP MASVS-STORAGE-1/2; Android FBE documentation.

---

### SEC-07 — Forum HTTP client lacks explicit hardening and consistency

**Status:** ✅ Resolved — `1899645`. Single `TornHttp` client factory (explicit timeouts, `ContentNegotiation`, User-Agent, `expectSuccess=false`); status and forum traffic share one client.

**Severity:** Low  
**CWE:** CWE-400 (Uncontrolled Resource Consumption)  
**Location:** `core/di/ServiceContainer.kt:50-55`,
`core/data/repo/ForumRepository.kt:120-127`,
`core/api/TornApiV2.kt:489-496`

**Description.** The main client is built by `TornApiV2.defaultClient()` with
`ContentNegotiation` and an application `User-Agent`. The forum client is a bare
`HttpClient(OkHttp)` with no `ContentNegotiation`, no application `User-Agent`,
and no explicit `HttpTimeout` policy. `TornRequester` parses JSON manually, so the
missing negotiation is not a correctness bug today, but the two clients have
different behavior and hardening.

Neither client installs Ktor's `HttpTimeout` plugin; both rely on OkHttp engine
defaults (connect/read timeouts) and have no request-level deadline.

**Impact.** A hung network call can occupy a coroutine and connection longer than
necessary; behavior differs between status and forum traffic; future changes
(logging, retries, headers) must be made twice. Availability/consistency, not
confidentiality.

**Remediation.**

- Create a single shared client factory with:
  - `install(HttpTimeout) { connectTimeoutMillis = 10_000; requestTimeoutMillis = 20_000; socketTimeoutMillis = 20_000 }`
  - `ContentNegotiation { json(TornJson) }`
  - `defaultRequest { header("User-Agent", ...) }`
  - `expectSuccess = false`
- Reuse it for both `TornApiV2` and `ForumRepository`.
- Add a `torn-efficient` comment/version header consistently.
- Add tests with `MockEngine` and a delayed response to verify timeouts.

**Verification.** `grep -rn "HttpClient(OkHttp)" app/src/main`; unit test a slow
response; toggle airplane mode during a refresh.

**References.** Ktor client timeout documentation.

---

### SEC-08 — Notifications expose game state on non-secure lock screens

**Status:** ✅ Resolved — `5dd6c56`. Shared `Notifier` factory builds every alert with `VISIBILITY_PRIVATE` and a generic `setPublicVersion("Torn alert — unlock to view")`; both channels default to `VISIBILITY_PRIVATE`.

**Severity:** Low  
**CWE:** CWE-359 (Exposure of Private Personal Information to an Unauthorized Actor)  
**Location:** `core/notif/NotificationScheduler.kt:35-68,70-102`,
`core/timer/TimerReceiver.kt:28-62`

**Description.** Notifications include specific game values and travel
destinations:

- "Energy full — Your energy is full (X/Y)."
- "Nerve full — Your nerve is full (X/Y)."
- "Arrived in <destination> — You have landed."
- Timer labels such as energy/nerve/travel/cooldown.

None of the builders call `setVisibility(VISIBILITY_SECRET)` or provide a
redacted `setPublicVersion`. The Android default is `VISIBILITY_PRIVATE`: content
is hidden on a secure lock screen but **shown in full on a non-secure lock
screen** and on the notification shade.

**Impact.** A nearby person or a device left unlocked can see the player's
energy/nerve levels and travel destination. Low sensitivity, but it is game state
the user may not want broadcast.

**Remediation.**

- Set `setVisibility(NotificationCompat.VISIBILITY_PRIVATE)` and provide a
  `setPublicVersion(...)` with generic text ("Torn alert — unlock to view").
- Or use `VISIBILITY_SECRET` if the user prefers no lock-screen content at all.
- Consider a user setting for notification detail.
- Keep the existing permission check and `SecurityException` catch.

**Verification.** On a test device, set lock screen to "show sensitive content"
and then "hide sensitive content"; confirm the notification body changes as
intended.

**References.** Android notification visibility documentation; OWASP
MASVS-PRIVACY.

---

### SEC-09 — API key entry is a plain text field

**Status:** ✅ Resolved — `8ad7200`. `PasswordVisualTransformation()`, `KeyboardType.Password` with autocorrect off, and `FLAG_SECURE` on the Account screen (verified: screenshot returns 0 bytes). An explicit autofill-exclusion attribute was not added; the password keyboard type is the active control.

**Severity:** Low  
**CWE:** CWE-549 (Missing Password Field Masking)  
**Location:** `feature/session/SessionScreen.kt:177-184`,
`MainActivity.kt:22-39`

**Description.** The API key is entered through a standard `OutlinedTextField`
with no `visualTransformation`, no `KeyboardType.Password`, no
`autoCorrectEnabled = false`, and no autofill exclusion. `MainActivity` does not
set `WindowManager.LayoutParams.FLAG_SECURE`.

**Impact.**

- The key is visible in plaintext while typed or pasted, including to shoulder
  surfers and screen recorders.
- The keyboard/IME may learn the key as a typed word, and autofill/password
  managers may offer to save it.
- Screenshots or screen recordings of the Account screen can capture the key.
- The key is cleared after save (`SessionScreen.kt:84`) and only a masked value is
  displayed afterwards, which limits the exposure window, but the entry moment
  remains unprotected.

**Remediation.**

- Use `PasswordVisualTransformation()` and
  `KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false)`.
- Disable autofill for this field (Compose semantics/`ContentType` or an
  `AndroidView` with `importantForAutofill = IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS`).
- Set `FLAG_SECURE` on the Account screen (or the whole activity if acceptable
  for a game companion). In Compose, set/clear it in a `DisposableEffect` tied to
  the screen.
- Optionally add a "show key" toggle for usability, defaulting to hidden.
- Keep clearing the input after save and never log the field value.

**Verification.** Attempt a screenshot/screen recording on the Account screen
(should be blocked); confirm keyboard suggestions do not retain the key; confirm
autofill does not offer the field.

**References.** Android `FLAG_SECURE` documentation; OWASP MASVS-PRIVACY;
CWE-549.

---

### SEC-10 — Supply-chain hardening gaps

**Status:** ✅ Resolved — `d2814b9`. Wrapper `distributionSha256Sum` added, Actions pinned to full commit SHAs, top-level `permissions: contents: read`, and `dependency-review` + `wrapper-validation` jobs added to CI.

**Severity:** Low  
**CWE:** CWE-1357 (Reliance on Insufficiently Trustworthy Component)  
**Location:** `gradle/wrapper/gradle-wrapper.properties:3`,
`.github/workflows/ci.yml`, `.github/workflows/push-guard.yml`

**Description.**

- The Gradle wrapper pins `gradle-8.11.1-bin.zip` by URL but has no
  `distributionSha256Sum`.
- GitHub Actions are referenced by mutable tags (`actions/checkout@v4`,
  `actions/setup-java@v4`, `gradle/actions/setup-gradle@v4`), not full commit
  SHAs.
- The workflows have no top-level `permissions:` block, so the default
  `GITHUB_TOKEN` permissions apply.
- CI has no dependency-review, secret-scanning, or wrapper-validation step.

**Impact.** A compromised Gradle distribution or action could execute arbitrary
code in CI or on a developer machine. An over-privileged token could modify the
repository. A leaked secret would not be caught by CI. This is a process risk,
not a runtime vulnerability in the app.

**Remediation.**

- Add `distributionSha256Sum=<sha256>` to `gradle-wrapper.properties` (obtain the
  official checksum for 8.11.1-bin).
- Pin Actions to full commit SHAs; let Dependabot update them.
- Add `permissions: contents: read` at the workflow level and grant additional
  scopes only to the jobs that need them.
- Add `gradle/actions/wrapper-validation`, `dependency-review-action`, and
  GitHub secret scanning/push protection.
- Consider Gradle dependency verification (`verification-metadata.xml`) for
  reproducible, tamper-evident builds.
- Keep the `push-guard` workflow as a best-effort PR-only guard.

**Verification.** Compare the wrapper checksum with the official Gradle release;
run the workflows with the new permissions; confirm Dependabot opens update PRs.

**References.** SLSA supply-chain guidance; GitHub Actions security hardening;
Gradle wrapper validation.

---

### SEC-11 — Removing the API key does not purge cached data

**Status:** ✅ Resolved — `a5f47bf`. `LocalDataPurger` cancels WorkManager refresh and armed timers, clears notification state, and empties status/events/chain tables on key removal; a confirmation dialog spells out what is deleted.

**Severity:** Low  
**CWE:** CWE-212 (Improper Removal of Sensitive Information Before Storage or
Transfer)  
**Location:** `core/data/prefs/SettingsRepository.kt:35-38`,
`feature/session/SessionViewModel.kt:64-67`,
`core/data/db/StatusDao.kt:20-21`, `core/data/db/EventDao.kt:24-25`,
`core/notif/RefreshScheduler.kt:38-41`

**Description.** "Remove key" calls `SettingsRepository.clearKey()`, which clears
the encrypted prefs entry and the plain `torn_settings` file, then resets the UI
state. It does **not**:

- clear the Room `status`, `events`, or `chain_targets` tables;
- cancel the WorkManager periodic/one-shot refresh;
- cancel scheduled exact alarms;
- reset the `torn_notif` transition flags.

The DAOs already expose `clear()` for status and events, but nothing calls them
on key removal. Events have a 30-day retention window
(`EventsRepository.kt:43-45`).

**Impact.** A user who removes the key (to switch accounts, lend the device, or
stop using the app) still has their game state, chain targets, and notes stored
locally and included in backup (SEC-02). This violates the reasonable expectation
that "Remove key" disconnects and cleans up. Low sensitivity, but a clear privacy
and data-lifecycle gap.

**Remediation.**

- On `clearKey()`, also:
  - `statusDao.clear()`, `eventDao.clear()`, and add/clear a `chainDao.clearAll()`;
  - `RefreshScheduler.cancel(context)`;
  - cancel scheduled timer alarms (or let them expire; they contain labels only);
  - clear `torn_notif`.
- Alternatively, offer "Remove key and delete local data" and keep "Remove key"
  as a lighter action, with clear UI copy.
- Document the behavior in the Account screen.
- Add a test that asserts all tables are empty after key removal.

**Verification.** Save a fake key, refresh, remove the key, then inspect
`databases/torn.db` with `sqlite3`; confirm table counts are zero and WorkManager
has no pending work.

**References.** OWASP MASVS-PRIVACY; Android data-deletion guidance.

---

### SEC-12 — Raw exception messages surfaced to the UI

**Status:** ✅ Resolved — `245cf68`. Centralized `ErrorMessages` maps every known exception to fixed user-facing text; unknown exceptions return a generic message and log only the sanitized class name.

**Severity:** Informational  
**CWE:** CWE-209 (Generation of Error Message Containing Sensitive Information)  
**Location:** `feature/status/StatusViewModel.kt:91-98`,
`feature/events/EventsViewModel.kt:119-126`,
`feature/status/FactionWarViewModel.kt:185-191`

**Description.** The view models map known exceptions to fixed strings, but the
fallback branches use `e.message`:

```kotlin
is ApiException -> e.message ?: "API error"
else -> e.message ?: "Refresh failed"
```

Transport errors are wrapped in `NetworkException` with a generic message, so the
current exposure is limited. A serialization error, SQLite error, or future
exception type could surface internal details (file paths, JSON fragments) to the
UI.

**Impact.** Local information disclosure to the device user; not remotely
exploitable. Could aid a shoulder-surfer or a screenshot.

**Remediation.** Map every known exception type to a fixed user-facing string;
for unknown exceptions, show a generic message and log only a sanitized class
name. Never include the API key or full URLs in error text (SEC-01). Add tests for
malformed responses and timeouts.

**Verification.** Inject a malformed JSON body and a timeout; confirm the UI shows
generic text.

**References.** CWE-209.

---

### SEC-13 — Masked key reveals its length

**Status:** ✅ Resolved — `8ad7200`. The mask is a fixed 16-character bullet string (Torn keys are a fixed 16 chars), so it leaks nothing.

**Severity:** Informational  
**CWE:** CWE-200 (Exposure of Sensitive Information to an Unauthorized Actor)  
**Location:** `feature/session/SessionViewModel.kt:105-109`

**Description.** The masked key is `"*".repeat(key.length)`, so the UI reveals the
exact key length. Torn API keys are a fixed 16 characters, so the practical
information gain is minimal.

**Impact.** Negligible; no partial key content is revealed (which is good).

**Remediation.** Use a fixed-length mask such as `"••••••••••••••••"` regardless
of the real length.

**Verification.** Save keys of different lengths and compare the displayed mask.

**References.** CWE-200.

---

### SEC-14 — Unused permission and unused dependencies

**Status:** ✅ Resolved — `bbc64b3`. `ACCESS_NETWORK_STATE` removed from the app manifest (WorkManager re-declares it; merged manifest unchanged) and `navigation-compose` removed. Ktor `websockets`/`sse` were left in place: they are transitive dependencies of the Ktor client modules in use, and excluding them risks breaking the client.

**Severity:** Informational  
**CWE:** CWE-272 (Least Privilege Violation)  
**Location:** `app/src/main/AndroidManifest.xml:5`,
`app/build.gradle.kts:70`, `gradle/libs.versions.toml:41-45`

**Description.**

- `ACCESS_NETWORK_STATE` is declared but no app code uses
  `ConnectivityManager`. WorkManager may declare/need it for network constraints;
  verify the merged manifest before removing it.
- `androidx.navigation:navigation-compose` is declared but unused (the app uses a
  simple bottom-nav shell, no `NavHost`).
- Ktor `websockets`/`sse` are transitive but unused.

Unnecessary permissions and libraries expand the attack surface and APK size.

**Impact.** Minimal; hygiene only.

**Remediation.** Remove `navigation-compose` if confirmed unused; remove
`ACCESS_NETWORK_STATE` from the app manifest if the library manifest merger still
provides it (or keep it with a comment); exclude unused Ktor modules if they are
not needed. Verify the merged manifest and run the test suite after removal.

**Verification.** `./gradlew :app:dependencies`; inspect
`app/build/intermediates/merged_manifest/debug/AndroidManifest.xml`; run
`lintDebug`.

**References.** Android permissions best practices; OWASP MASVS-PLATFORM.

---

### SEC-15 — `USE_EXACT_ALARM` is Play-policy sensitive

**Status:** ✅ Resolved — distribution documented as sideload-only in `docs/distribution.md`. Both `USE_EXACT_ALARM` and `SCHEDULE_EXACT_ALARM` remain declared; the runtime guard (`TimerService.exactAlarmsAllowed()` + `openExactAlarmSettings()`) handles revoked `SCHEDULE_EXACT_ALARM` gracefully. No Play policy review required.

**Severity:** Informational  
**CWE:** N/A (policy/compliance)  
**Location:** `app/src/main/AndroidManifest.xml:12-13`,
`core/timer/TimerService.kt:84-96`

**Description.** The app declares both `SCHEDULE_EXACT_ALARM` and
`USE_EXACT_ALARM`. `USE_EXACT_ALARM` is auto-granted, but Google Play restricts it
to alarm-clock and calendar apps. The app is a game companion, so a Play review
could reject it. The code does guard `SCHEDULE_EXACT_ALARM` at runtime with
`canScheduleExactAlarms()` and deep-links to the settings page.

**Impact.** Distribution/compliance risk, not a security vulnerability. A private
or sideloaded build is unaffected.

**Remediation.** If the app is distributed via Play, verify eligibility or use
`SCHEDULE_EXACT_ALARM` only (user-grantable) with the existing runtime prompt. If
sideloaded, document the distribution model. Keep the runtime guard.

**Verification.** Install on Android 13+ with the permission revoked; confirm the
app prompts and does not crash; review the Play policy for exact alarms.

**References.** Android exact alarm permissions; Google Play policy.

---

### SEC-16 — Torn API error-code mapping is inconsistent and partly incorrect

**Status:** ✅ Resolved — `915d4a1`. The parser is centralized in `TornApiErrors.throwIfApiError()`, shared by both `TornApiV2` and `TornRequester`, and aligned with Torn's published codes: `2 → InvalidKeyException`, `5 → RateLimitException`, `7/16 → AccessLevelException`, `14 → DailyLimitException`, and `9/10/11` (API disabled / key owner in federal jail / key change error) plus unknown codes → `ApiResponseException` carrying the code. `TornApiErrorsTest` covers codes 2, 5, 7, 9, 10, 11, 14, 16 and the pass-through edge cases.

**Severity:** Informational  
**CWE:** CWE-684 (Incorrect Provision of Specified Functionality)  
**Location:** `core/api/TornApiV2.kt:295-301`,
`core/api/TornRequester.kt:64-70`

**Description.** The two API clients map Torn error codes differently:

- `16` → `RateLimitException` in `TornApiV2`, but `AccessLevelException` in
  `TornRequester`.
- Both map `9, 10, 11` → `DailyLimitException`.

Torn's published error codes say:

| Code | Meaning |
|---|---|
| 2 | Incorrect key |
| 5 | Too many requests |
| 7 | Incorrect ID-entity relation (private selection) |
| 9 | API disabled |
| 10 | Key owner is in federal jail |
| 11 | Key change error |
| 14 | Daily read limit reached |
| 16 | Access level of this key is not high enough |

So code 16 should be an access-level error (the `TornRequester` mapping is
correct, the `TornApiV2` one is not), and `9/10/11` should not be reported as
"daily limit". This is a correctness/UX bug, not a vulnerability; it can mislead
the user about why a request failed.

**Impact.** Wrong user-facing error messages; possible confusion during
rate-limit or access-level troubleshooting. No security impact.

**Remediation.** Centralize the error parser in one place (or share it between
clients), align the mapping with Torn's published codes, and add unit tests for
codes 2, 5, 7, 9, 10, 11, 14, and 16.

**Verification.** Unit tests with synthetic error bodies; manual check against the
Torn documentation.

**References.** Torn API error codes
(`https://www.torn.com/api.html#errorcodes`).

---

### SEC-17 — `fallbackToDestructiveMigration` can wipe cached data

**Status:** ✅ Resolved — `fb4e3d5`. Migrations added for all historical versions (v1→v2→v3→v4), all additive columns on the `status` table; `exportSchema = true` with schema v4 JSON committed to `app/schemas/`; `fallbackToDestructiveMigration()` retained for debug builds only. Migration test infrastructure (`room-testing`) is in deps; instrumented tests can be added in a follow-up.

**Severity:** Informational  
**CWE:** N/A (availability/data loss)  
**Location:** `core/data/db/TornDatabase.kt:24-27`

**Description.** Room is configured with `fallbackToDestructiveMigration()`, and
`exportSchema = false`. Any schema change without a migration silently deletes
and recreates the database.

**Impact.** Data loss (status cache, events, chain targets/notes) on upgrade.
Availability/UX, not confidentiality or integrity of remote data.

**Remediation.** Add real Room migrations for schema changes; enable
`exportSchema = true` and commit schema snapshots; keep destructive fallback only
for debug builds or pre-release versions. Add migration tests.

**Verification.** Build an old schema, upgrade the app, and confirm data survives;
run Room migration tests.

**References.** Android Room migrations documentation.

---

### SEC-18 — `MainActivity` is exported (launcher-only)

**Status:** ➖ Accepted — launcher-only export is expected; no change needed. Revisit if deep links are added.

**Severity:** Informational  
**CWE:** CWE-926 (Improper Export of Android Application Components)  
**Location:** `app/src/main/AndroidManifest.xml:26-35`, `MainActivity.kt:22-39`

**Description.** `MainActivity` is `android:exported="true"` with the standard
`MAIN`/`LAUNCHER` intent filter. There are no deep links, custom schemes,
`VIEW`/`BROWSABLE` filters, or `getIntent()`/extras handling. The only other app
component, `TimerReceiver`, is `exported="false"`.

**Impact.** Any app can launch the activity, but it exposes no sensitive
parameters or actions. This is the expected configuration for a launcher
activity.

**Remediation.** No change needed. If deep links or share intents are added later,
validate and allowlist them, never perform destructive actions from an exported
intent, and avoid reading sensitive extras.

**Verification.** `adb shell am start -n com.torn.efficient/.MainActivity` from a
second app/UID; confirm no state change or sensitive action.

**References.** Android exported components guidance; OWASP MASVS-PLATFORM.

---

### SEC-19 — Future v1 WebView/userscript design would be High risk

**Status:** ➖ Future — not present in the current code. The §10 controls must be met before any WebView is introduced.

**Severity:** Design risk (High if implemented as documented; **not present in
the current code**)  
**CWE:** CWE-749 (Exposed Dangerous Method or Function), CWE-79 (Cross-Site
Scripting), CWE-200  
**Location:** v1 browser design (Roadmap & scope page on the docs site), `README.md`

**Description.** The v1 roadmap describes an on-demand in-app browser with a
scoped userscript runtime:

- a single `WebView` with `CookieManager` session persistence, sharing Torn login
  cookies;
- JavaScript injection via Chrome DevTools Protocol
  (`Page.addScriptToEvaluateOnNewDocument`), which requires
  `WebView.setWebContentsDebuggingEnabled(true)` and a local DevTools socket;
- `evaluateJavascript` and `shouldInterceptRequest` HTML wrapping;
- a JavaScript-to-native bridge exposing `window.PDA_httpGet`, `PDA_httpPost`, and
  `GM_xmlhttpRequest` with a `@connect` allowlist;
- the document itself notes that scripts are untrusted and that Android WebView
  has no isolated worlds.

There is **no WebView code or dependency in the current tree** (verified by
repo-wide search). This finding is a pre-implementation threat model, not a
current vulnerability.

**Impact if implemented as written.** A malicious or compromised userscript runs
in the same JavaScript world as the Torn page and can:

- read the page's DOM, session cookies, and any tokens available to the page;
- call the native HTTP bridge, bypassing CORS and the `@connect` allowlist if the
  bridge does not enforce it independently;
- perform game actions (if the bridge or page exposes them) and exfiltrate data;
- abuse the DevTools socket if debugging is left enabled in release builds;
- inject content through `shouldInterceptRequest` or `evaluateJavascript` in ways
  that bypass navigation allowlists.

**Recommendations before any v1 implementation.**

1. Treat the WebView and every userscript as untrusted. Do not expose the API key
   or session cookies to JavaScript.
2. Prefer `WebViewCompat.addWebMessageListener` with explicit allowed-origin rules
   over `addJavascriptInterface`; enforce the allowlist on the native side, not
   only in JS.
3. Keep `setAllowFileAccess(false)`, `setAllowContentAccess(false)`,
   `setJavaScriptCanOpenWindowsAutomatically(false)`,
   `setSupportMultipleWindows(false)`, and a strict `shouldOverrideUrlLoading`
   allowlist.
4. Use `WebViewAssetLoader` for local content; never load `file://` URLs.
5. Do not enable `setWebContentsDebuggingEnabled(true)` in release builds; gate it
   behind `BuildConfig.DEBUG` and remove the DevTools socket path from production.
6. Isolate cookies: do not share the Torn web session with third-party scripts;
   use a separate cookie store or a dedicated WebView profile.
7. Apply a Content Security Policy and sanitize any HTML produced by
   `shouldInterceptRequest` or forum content.
8. Consider running the WebView in a separate process and restricting the bridge
   to a small, typed command set with per-command authorization.
9. Write a dedicated threat model and security tests before shipping v1; consider
   keeping the app native/read-only if the userscript risk cannot be contained.

**Verification.** Not applicable until v1 exists. When it does, test with a
malicious script that attempts cookie/key exfiltration, bridge abuse, navigation
bypass, and DevTools access.

**References.** Android WebView security best practices; OWASP MASVS-PLATFORM;
the "Roadmap & scope" page on the docs site (v1 browser design).

---

## 5. Positive controls

The following controls are present and materially reduce risk:

1. **No dynamic content execution surface today.** No WebView, JavaScript
   interface, `evaluateJavascript`, reflection, `DexClassLoader`,
   `Runtime.exec`, `ProcessBuilder`, native library loading, or downloaded code.
2. **Strong key storage.** `EncryptedSharedPreferences` with an AES-256-GCM
   Keystore master key, AES-256-SIV keys, AES-256-GCM values; self-healing reset;
   explicit in-memory fallback with a UI warning when the Keystore is unusable.
3. **Backup disabled.** `allowBackup="false"` excludes all app data (DB and
   prefs) from backup/transfer; the `backup_rules.xml` and
   `data_extraction_rules.xml` files are retained as documentation only
   (SEC-02, resolved).
4. **Key never persisted elsewhere.** Verified absent from Room entities,
   WorkManager input data, logs, `println`, and source control. Unit tests use
   fake keys.
5. **Minimal component exposure.** One exported launcher activity with no deep
   links; one non-exported receiver; library components are protected by
   signature/`DUMP` permissions.
6. **Network hygiene.** HTTPS-only fixed endpoint, cleartext disabled by
   `targetSdk 35`, no custom trust manager, no HTTP logging interceptor, no
   analytics/crash SDK, no third-party data egress.
7. **Immutable `PendingIntent`s.** All reviewed `PendingIntent`s use
   `FLAG_IMMUTABLE`.
8. **Conservative rate limiting.** A priority-aware governor caps traffic at
   15 calls/minute, well below Torn's 100/minute limit, reducing abuse and
   accidental key lockout.
9. **Safe rendering.** Forum and event content is rendered with Compose `Text`,
   not HTML/WebView. `contentHtml` is never displayed. The regex-based
   `cleanEventText()` is not a sanitizer, but its output only reaches `Text`.
10. **Release minification.** R8 is enabled for release, raising the bar for
    casual reverse engineering.
11. **No secrets in the tracked tree.** `git ls-files` and pattern scans found no
    keystores, tokens, or private keys.
12. **Good test hygiene.** Tests use `MockEngine` and fake keys; no real
    credentials are committed.

---

## 6. Android platform review

### 6.1 Manifest summary

| Item | Value | Assessment |
|---|---|---|
| `INTERNET` | Declared | Required |
| `ACCESS_NETWORK_STATE` | Not declared | Removed (SEC-14); WorkManager re-declares it if needed |
| `POST_NOTIFICATIONS` | Declared | Required on Android 13+; requested at runtime |
| `SCHEDULE_EXACT_ALARM` | Declared | User-revocable; runtime guard present |
| `USE_EXACT_ALARM` | Declared | Auto-granted; Play-policy sensitive (SEC-15) |
| `allowBackup` | `false` | Backup disabled (SEC-02) |
| `fullBackupContent` | Not set | Removed with `allowBackup="false"` (SEC-02) |
| `dataExtractionRules` | Not set | Removed with `allowBackup="false"` (SEC-02) |
| `debuggable` | Not set | Release not debuggable; debug builds are debuggable by default |
| `usesCleartextTraffic` | Not set | Defaults to `false` for `targetSdk 35` |
| `networkSecurityConfig` | `@xml/network_security_config` | Cleartext disabled, system-only trust anchors (SEC-03) |

### 6.2 Components

| Component | Exported | Notes |
|---|---|---|
| `.MainActivity` | `true` | Launcher only; no deep links/extras (SEC-18) |
| `.core.timer.TimerReceiver` | `false` | Explicit immutable `PendingIntent` from `AlarmManager` |
| Library components | Varies | WorkManager `SystemJobService` (`BIND_JOB_SERVICE`), `DiagnosticsReceiver`/`ProfileInstallReceiver` (`DUMP`), `InitializationProvider` (not exported) |

The app defines no services, providers, or additional receivers. `TimerService` is
a plain Kotlin class, not an Android `Service`.

### 6.3 Backup and device transfer

Covered in SEC-02. The key file exclusion is correct, but the rest of the app's
data is included. For a private read-only client, disabling backup entirely is the
cleanest fix.

### 6.4 Notifications and exact alarms

- Notification channels are created at startup and defensively in the receiver.
- `POST_NOTIFICATIONS` is checked before posting; `SecurityException` is caught.
- Exact alarms are guarded by `canScheduleExactAlarms()` and deep-link to
  settings.
- Notification content is redacted on non-secure lock screens via a generic
  public version (SEC-08, resolved).

### 6.5 Background work

- WorkManager runs a 15-minute periodic refresh and opportunistic one-shots.
- The worker self-gates on `hasKey` and does not carry the key in input `Data`.
- No 1-second loops or always-on services.

### 6.6 Storage sandboxing

- No external storage, `MediaStore`, `openFileOutput`, or `FileOutputStream`.
- Room and prefs are app-private; backup is the main escape path (SEC-02).
- The database is not encrypted (SEC-06, mitigated: FBE + backup exclusion + local delete; SQLCipher not adopted per AGENTS.md §4).

---

## 7. Data storage and privacy review

### 7.1 Data inventory

| Data | Location | Protection | Backup | Retention |
|---|---|---|---|---|
| API key | `torn_secure_prefs` (EncryptedSharedPreferences + Keystore) | AES-256-SIV/GCM, Keystore master key | Excluded | Until removed |
| Key validity/timestamp | `torn_settings` plain prefs | App sandbox | Included (SEC-02) | Until removed |
| Notification transition flags | `torn_notif` plain prefs | App sandbox | Included (SEC-02) | Persistent |
| Status snapshot | Room `status` | App sandbox, plaintext | Included (SEC-02) | Latest only |
| Events | Room `events` | App sandbox, plaintext | Included (SEC-02) | 30 days |
| Chain targets/notes | Room `chain_targets` | App sandbox, plaintext | Included (SEC-02) | Until deleted |
| Chain state | Room `chain_state` | App sandbox, plaintext | Included (SEC-02) | Latest only |
| Logs | `logcat` | No secrets; a few `Log.w` with throwable causes | N/A | OS-managed |
| Notifications | System shade/lock screen | Visibility default `PRIVATE` | N/A | Until dismissed |

### 7.2 Key lifecycle

1. User pastes the key into `SessionScreen`.
2. `SessionViewModel.saveKey()` trims it and calls
   `SettingsRepository.saveKey()`.
3. `SecureKeyStore.writeKey()` stores it in `EncryptedSharedPreferences`.
4. `SettingsRepository.saveKey()` clears the cached validity flag.
5. `RefreshScheduler.refreshNow()` and `validate()` verify the key.
6. The key is read lazily on every request through `keyProvider`.
7. `clearKey()` clears the secure prefs and the plain settings file, and
   `LocalDataPurger` empties the Room cache, cancels WorkManager refresh and
   armed timers, and resets notification state (SEC-11, resolved).

### 7.3 Logging and clipboard

- Logging is limited to `TornApiV2` (a parse-fallback warning) and
  `SecureKeyStore` (Keystore/prefs failures with throwable causes). No API key,
  no request URLs, no request bodies.
- No clipboard usage anywhere. The key is pasted via the normal text field, which
  means the clipboard itself is the user's responsibility.
- No analytics, crash reporting, advertising, or telemetry SDKs.

### 7.4 Privacy observations

- Notifications reveal game state on non-secure lock screens (SEC-08, resolved).
- Cached data survives key removal (SEC-11, resolved) and was backed up
  (SEC-02, resolved).
- The app collects no personal data beyond what Torn returns for the key.
- Torn's API terms require keeping keys and data confidential; the app's local-only
  design aligns with that.

---

## 8. Network and cryptography review

### 8.1 Endpoints and transport

- Single hardcoded host: `https://api.torn.com/v2/` in `TornApiV2.kt:267` and
  `TornRequester.kt:32`.
- No remote config, no dynamic base URL, no WebSocket, no cleartext fallback.
- `targetSdk 35` disables cleartext by default; no `usesCleartextTraffic` override.
- No HTTP logging interceptor, no `slf4j` Android binding (Ktor's logging facade
  is a no-op), so requests are not logged by default.

### 8.2 Authentication

- API key is a query parameter on every request (SEC-01, resolved: URLs are
  built through `TornUrl` and redacted before any logging or exception cause).
- The key is read lazily from `SettingsRepository`, so a key change takes effect
  without recreating the API client.
- Key validation is one `user?selections=basic` call; only
  `InvalidKeyException` maps to `false`.

### 8.3 TLS and certificate handling

- System trust anchors only via `network_security_config.xml`; no custom
  `TrustManager`, `SSLContext`, `HostnameVerifier`, or `CertificatePinner`.
- No certificate pinning (SEC-03, resolved for the NSC; pinning deferred until
  OkHttp is upgraded past CVE-2026-129482).
- OkHttp defaults handle redirects; because the key is in the query string, a
  redirect whose `Location` includes the query would carry it. TLS protects the
  redirect from network tampering, but the URL remains sensitive (SEC-01).

### 8.4 Error handling

- HTTP 429 → `RateLimitException`; non-2xx → `NetworkException`.
- Torn's HTTP-200 JSON error bodies are parsed and mapped by the centralized
  `TornApiErrors` parser (SEC-16, resolved).
- Transport exceptions are wrapped with generic messages and redacted causes
  (SEC-01, resolved).
- View models map known exceptions to fixed strings via `ErrorMessages`; unknown
  exceptions return a generic message (SEC-12, resolved).

### 8.5 Rate limiting

- Client-side governor: 15 calls/minute, priority queue, in-flight coalescing.
- This is below Torn's 100/minute per-key limit, reducing the chance of lockout
  and accidental load.

### 8.6 Cryptography

- The app does not implement custom cryptography. It uses
  `EncryptedSharedPreferences` (AndroidX Security) with AES-256-SIV/GCM and an
  Android Keystore master key.
- No hardcoded keys, IVs, or salts.
- The main cryptographic risk is dependency age (SEC-04), not the design.

---

## 9. Dependency and supply-chain review

### 9.1 Direct dependencies

From `app/build.gradle.kts` and `gradle/libs.versions.toml`:

| Dependency | Version | Purpose | Notes |
|---|---|---|---|
| AndroidX Core KTX | 1.15.0 | Android primitives | Current at assessment |
| Activity Compose | 1.10.0 | Compose host | Current |
| Compose BOM / Material3 | 2024.12.01 / 1.3.1 | UI | Current at assessment |
| Lifecycle | 2.8.7 | ViewModel/state | Current |
| Navigation Compose | — | Removed | Removed (SEC-14) |
| Room | 2.6.1 | Local database | Current |
| `androidx.security:security-crypto` | 1.1.0 | Key storage | Upgraded from 1.1.0-alpha06 (SEC-04) |
| `com.google.crypto.tink:tink-android` | 1.24.0 (constraint) | Key storage | Explicit constraint added (SEC-04) |
| WorkManager | 2.10.0 | Background refresh | Current |
| Ktor client | 3.0.3 | HTTP | Upgrade to 3.6.x still open (SEC-04) |
| kotlinx.serialization | 1.7.3 | JSON | Current |
| kotlinx.coroutines | 1.9.0 | Concurrency | Current |

### 9.2 Notable transitives

- `com.google.crypto.tink:tink-android` — now constrained to 1.24.0 via an
  explicit version constraint (was 1.8.0 via `security-crypto`); see SEC-04.
- `com.google.code.gson:gson:2.8.9` (via Tink) — CVE-2022-25647 fixed in 2.8.9;
  no known issue here.
- `com.squareup.okhttp3:okhttp:4.12.0`, `okio:3.9.1` — still at the assessed
  versions; upgrade to 5.x is the open part of SEC-04.
- `io.ktor:ktor-websockets`, `ktor-sse` — transitive dependencies of the Ktor
  client modules in use; kept in place (SEC-14).
- `org.slf4j:slf4j-api:2.0.16` — no Android binding, so Ktor logging is a no-op;
  this is a positive control against accidental request logging.
- `androidx.profileinstaller:1.4.0` — standard AndroidX component.

### 9.3 Supply-chain controls

Covered in SEC-10. The repository already has a pre-push hook and a push-guard
workflow to enforce PR-only changes, which is a good process control. The
remaining gaps are wrapper checksum, action pinning, CI permissions, and
dependency/secret scanning.

### 9.4 Reproducibility

- Dependency locking is now enabled (`lockAllConfigurations`) and the lockfiles
  are committed (SEC-04).
- The Gradle distribution is checksum-pinned with `distributionSha256Sum`
  (SEC-10).
- Release builds are signed in CI and an unsigned or debug-signed APK is refused
  (SEC-05).
- `verification-metadata.xml` is still absent; these are process improvements,
  not runtime vulnerabilities. They matter more if the app is distributed to
  other users.

---

## 10. Future WebView and userscript threat model

This section expands SEC-19 because it is the largest future risk in the
repository.

### 10.1 Proposed design (v1 on-demand browser — ships with the actions feature)

- A single `WebView` loads Torn pages.
- `CookieManager` persists the Torn login session.
- Userscripts are injected via CDP
  (`Page.addScriptToEvaluateOnNewDocument`), requiring
  `setWebContentsDebuggingEnabled(true)` and a local DevTools socket.
- `evaluateJavascript` and `shouldInterceptRequest` wrap/modify page HTML.
- `window.PDA_httpGet`, `window.PDA_httpPost`, and `GM_xmlhttpRequest` expose a
  native HTTP bridge with a `@connect` allowlist.
- The document acknowledges that scripts are untrusted and that Android WebView
  has no isolated worlds.

### 10.2 Threat scenarios

| Scenario | Preconditions | Impact |
|---|---|---|
| Malicious userscript reads the DOM/cookies and exfiltrates the session | User installs/imports a script | Account compromise |
| Script calls the native bridge to bypass CORS/allowlist and reach arbitrary hosts | Bridge trusts script input | Data exfiltration, SSRF-like abuse |
| Script performs in-game actions through the page or bridge | Page/bridge exposes actions | Account damage, item/money loss |
| DevTools socket left enabled in release | Attacker on same device/ADB | Full page/JS control |
| `shouldInterceptRequest` injects attacker-controlled HTML | Weak origin/HTML handling | XSS, credential theft |
| Navigation allowlist bypass via redirects/`javascript:`/`intent:` URLs | Weak URL validation | Phishing, data exfiltration |

### 10.3 Required controls before v1

1. **No secret exposure to JS.** Never expose the API key or session cookies to
   the WebView or the bridge. Prefer API-key-only requests from native code.
2. **Origin-scoped bridge.** Use `WebViewCompat.addWebMessageListener` with
   allowed-origin rules; validate the origin and command on the native side.
   Avoid `addJavascriptInterface` for untrusted content.
3. **Typed, minimal bridge API.** A small command allowlist with per-command
   authorization; no arbitrary URL/method/body passthrough.
4. **WebView hardening.** Disable file/content access, multiple windows, and
   JavaScript popups; allowlist navigation; use `WebViewAssetLoader`; never load
   `file://`.
5. **No debugging in release.** `setWebContentsDebuggingEnabled` only in debug
   builds; no DevTools socket in production.
6. **Cookie isolation.** Do not share the Torn web session with third-party
   scripts; use a separate profile/cookie store.
7. **CSP and sanitization.** Apply a strict CSP to wrapped HTML and sanitize any
   server content before injection.
8. **Process isolation.** Consider a separate process for the WebView and a
   restricted IPC surface.
9. **Security tests.** Malicious-script tests for cookie/key exfiltration, bridge
   abuse, navigation bypass, and DevTools access.
10. **Decision gate.** If these controls cannot be met, keep the app native and
    read-only. The current zero-WebView architecture is a security strength.

---

## 11. Prioritized remediation roadmap

| Priority | Finding | Action | Effort | Risk if ignored | Status |
|---|---|---|---|---|---|
| **P0** | SEC-01 | Verify header auth; switch or add URL redaction + regression test | S–M | Key leak via logs/crash reports | ✅ `d6cc8d5` |
| **P0** | SEC-02 | Disable backup or exclude DB/prefs | S | Game data/notes exposed via backup | ✅ `917daba` |
| **P0** | SEC-09 | Mask key input, disable autofill/IME, consider `FLAG_SECURE` | S | Key visible in screenshots/recordings | ✅ `8ad7200` |
| **P0** | SEC-05 | Configure release signing and document it | S–M | Unsigned/updatable-by-anyone release | ✅ `e307cec` |
| **P1** | SEC-04 | Upgrade `security-crypto`/Ktor/OkHttp; add SCA | M | Latent vulnerable dependency | ⚠️ `141414a` (Ktor/OkHttp open) |
| **P1** | SEC-03 | Add NSC; upgrade OkHttp before any pinning | S–M | MITM on rooted/enterprise devices | ✅ `c137af8` (pinning deferred) |
| **P1** | SEC-11 | Purge Room/WorkManager/notif state on key removal | S | Cached data persists after disconnect | ✅ `a5f47bf` |
| **P1** | SEC-10 | Wrapper checksum, action pinning, CI permissions, scans | S–M | CI/supply-chain compromise | ✅ `d2814b9` |
| **P2** | SEC-06 | Exclude DB from backup; consider SQLCipher if threat model requires | S–L | Plaintext data at rest | ✅ Mitigated (FBE + backup exclusion + local delete; SQLCipher not adopted — see Status) |
| **P2** | SEC-07 | Shared client factory with timeouts/UA/JSON | S | Hangs/inconsistent behavior | ✅ `1899645` |
| **P2** | SEC-08 | Redact notification content on lock screen | S | Game state visible on non-secure lock screen | ✅ `5dd6c56` |
| **P2** | SEC-12 | Fixed error strings; sanitize unknown errors | S | Internal detail disclosure | ✅ `245cf68` |
| **P2** | SEC-13 | Fixed-length mask | XS | Key length disclosure | ✅ `8ad7200` |
| **P2** | SEC-14 | Remove unused permission/dependencies | S | Extra surface/size | ✅ `bbc64b3` |
| **P2** | SEC-15 | Confirm Play policy or document sideload | XS | Distribution rejection | ✅ `docs/distribution.md` |
| **P2** | SEC-16 | Fix error-code mapping; share parser | S | Misleading errors | ✅ `915d4a1` |
| **P2** | SEC-17 | Real Room migrations; export schema | S–M | Data loss on upgrade | ✅ `fb4e3d5` |
| **P2** | SEC-18 | Keep launcher export; validate any future deep links | XS | None today | ➖ Accepted |
| **Design** | SEC-19 | Threat model and controls before v1 WebView | L | Account compromise via userscripts | ➖ Future |

Effort: XS < 1 hour, S = 1–4 hours, M = 1–2 days, L = 1+ week.

---

## 12. Limitations and out-of-scope

- **Static only.** No device, emulator, or Waydroid testing was performed for this
  report. Findings such as backup behavior, lock-screen visibility, and screenshot
  protection should be validated on a device.
- **No dynamic exploitation.** No attempt was made to exploit the app, hook TLS,
  or extract data from a rooted device.
- **Manual dependency review.** Versions and public advisories were checked
  manually; no SCA tool was run. Treat SEC-04 as a starting point, not an
  exhaustive CVE list.
- **Git history.** The tracked tree was scanned for secrets; history was not
  replayed commit by commit. A history scan (e.g., `gitleaks`) is recommended
  before public release.
- **Third-party code.** Library internals were not audited; only versions and
  known advisories were reviewed.
- **Future features.** v1/v2 features (WebView, userscripts, actions) are not
  implemented and are out of scope except for the design threat model in §10.
- **No guarantee of completeness.** A clean report does not prove the absence of
  vulnerabilities.

---

## 13. Appendix

### 13.1 Commands and checks used

```bash
# Identify the assessed commit
git rev-parse HEAD

# Tracked-file secret scan (names)
git ls-files | grep -iE 'keystore|\.jks|secret|token|\.env|local\.properties|\.pem|\.p12'

# Dangerous API search (main source)
grep -rnE 'WebView|addJavascriptInterface|evaluateJavascript|loadUrl|setJavaScriptEnabled|Runtime\.getRuntime|ProcessBuilder|DexClassLoader|Class\.forName|ClipboardManager|setPrimaryClip|MediaStore|getExternalFilesDir|FileOutputStream|openFileOutput' app/src/main

# Logging search
grep -rnE 'Log\.|println|System\.out|printStackTrace' app/src/main/kotlin

# Dependency tree
./gradlew :app:dependencies

# Quality gates
./gradlew testDebugUnitTest lintDebug
```

### 13.2 Key file references

| Area | File |
|---|---|
| Manifest | `app/src/main/AndroidManifest.xml` |
| Backup rules | `app/src/main/res/xml/backup_rules.xml`, `data_extraction_rules.xml` |
| Key storage | `core/data/prefs/SecureKeyStore.kt`, `SettingsRepository.kt` |
| API clients | `core/api/TornApiV2.kt`, `TornRequester.kt`, `RateGovernor.kt` |
| DI wiring | `core/di/ServiceContainer.kt` |
| Room | `core/data/db/TornDatabase.kt`, `Entities.kt`, `EventEntity.kt`, `ChainEntities.kt` |
| Notifications | `core/notif/NotificationScheduler.kt`, `TimerReceiver.kt` |
| Session UI | `feature/session/SessionScreen.kt`, `SessionViewModel.kt` |
| Build/CI | `app/build.gradle.kts`, `gradle/libs.versions.toml`, `.github/workflows/` |
| Future design | "Roadmap & scope" page on the docs site (v1 browser) |

### 13.3 References

- Torn API documentation: <https://www.torn.com/api.html>
- Android Auto Backup: <https://developer.android.com/identity/data/autobackup>
- Android data-extraction rules: <https://developer.android.com/about/versions/12/backup-restore>
- Android Network Security Configuration: <https://developer.android.com/privacy-and-security/security-config>
- Android WebView security: <https://developer.android.com/privacy-and-security/security-tips#WebView>
- Android `FLAG_SECURE`: <https://developer.android.com/reference/android/view/WindowManager.LayoutParams#FLAG_SECURE>
- OWASP MASVS: <https://mas.owasp.org/MASVS/>
- OWASP MASTG: <https://mas.owasp.org/MASTG/>
- CWE-598, CWE-532, CWE-530, CWE-295, CWE-1104, CWE-1395, CWE-347, CWE-312,
  CWE-400, CWE-359, CWE-549, CWE-1357, CWE-212, CWE-209, CWE-200, CWE-272,
  CWE-684, CWE-926, CWE-749, CWE-79: <https://cwe.mitre.org/>
- NVD: <https://nvd.nist.gov/>; OSV: <https://osv.dev/>; GitHub Advisories:
  <https://github.com/advisories>

### 13.4 Glossary

| Term | Meaning |
|---|---|
| Keystore | Android hardware-backed key storage used to protect the encrypted prefs |
| EncryptedSharedPreferences | AndroidX Security wrapper that encrypts keys and values |
| Room | AndroidX SQLite abstraction used for the local cache |
| WorkManager | AndroidX background job scheduler |
| NSC | Network Security Configuration |
| SCA | Software Composition Analysis (dependency vulnerability scanning) |
| CVSS | Common Vulnerability Scoring System |
| CWE | Common Weakness Enumeration |
| MITM | Man-in-the-middle |
| FBE | File-Based Encryption (Android) |

---

*Prepared from the source tree at commit `f2e696e` (`develop`). Re-run this
assessment after any change to key handling, networking, backup configuration, or
the planned WebView/userscript feature.*
