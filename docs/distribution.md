# Distribution Model

`torn-efficient` is distributed as a **sideload-only** Android application.

## Channels

- **GitHub Releases** — signed debug APKs for direct install
- **Manual build** — `./gradlew assembleDebug` produces `app/build/outputs/apk/debug/app-debug.apk`

## Not distributed via

- Google Play Store
- Any third-party store (F-Droid, Aurora, etc.)

## Rationale

The app targets a single-user workflow (personal Torn API key) and uses:

- `android.permission.USE_EXACT_ALARM` (auto-granted, Play-restricted to alarm/calendar apps)
- `android.permission.SCHEDULE_EXACT_ALARM` (user-revocable, always permitted)

The Play policy for `USE_EXACT_ALARM` is aimed at alarm-clock/calendar apps; this app is a game companion, so the exact-alarm path exists only as the fallback for devices without a clock app.

## Android 13+ exact alarms

Both permissions are declared in the manifest, but they are only needed by the **fallback** path: double-tap timers normally create a system clock timer (`AlarmClock.ACTION_SET_TIMER`), which needs no exact-alarm grant. When no clock app accepts the timer, the app checks `AlarmManager.canScheduleExactAlarms()` at runtime (`TimerService.exactAlarmsAllowed()`). If the user revokes `SCHEDULE_EXACT_ALARM`, the timer UI shows a toast and deep-links to the system "Alarms & reminders" settings page for the app.

No Play policy review is required.

## Build verification

```bash
./gradlew testDebugUnitTest lintDebug assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```
