# Screenbuddy

Live, on-device screen time tracker for Android. Shows a persistent notification with your running screen time total, top apps, budget progress, and pickup count — no cloud, no accounts, no accessibility service. See [pulsetime-app-spec.md](pulsetime-app-spec.md) for the full product spec this implements (MVP scope, Phase 1).

## Tech stack

- Kotlin, native Android (no cross-platform framework — the spec requires direct `UsageStatsManager`/foreground-service access)
- Jetpack Compose (UI)
- Room (SQLite) for `daily_summary` / `app_usage` / `settings`
- DataStore Preferences for lightweight settings (budget, update cadence)
- Glance for the home screen widget
- minSdk 26, targetSdk/compileSdk 34

## Getting started

1. Open the project root in Android Studio (Koala or newer recommended).
2. Let Gradle sync — it will resolve the AGP/Kotlin/Compose/Room versions automatically.
3. Run on a device or emulator (API 26+).
4. On first launch, the app requests notification permission (API 33+) and prompts you to grant **Usage Access** in system settings (`Settings > Apps > Special app access > Usage access`) — this is required for `UsageStatsManager` to report per-app time.

## Architecture notes

- `tracking/ScreenStateReceiver` listens for `SCREEN_ON`/`SCREEN_OFF`/`USER_PRESENT` and starts/stops `tracking/ScreenTimeService`, a foreground service that only runs while the screen is on.
- `tracking/UsageStatsRepository` reads true per-app foreground time from `UsageStatsManager` by walking `UsageEvents` since midnight — the OS already aggregates this, so the app never does its own background polling.
- The service reconciles against the OS on a configurable cadence (default 60s, configurable to 30s in Settings) and redraws the notification only on that same cadence.
- `widget/ScreenbuddyWidget` (Glance) mirrors the live total on the home screen.
- No `INTERNET` permission is declared; all storage is local (Room + DataStore).

## Project status

MVP (Phase 1) per the spec: live notification, daily budget, pickup counter, per-app top-3 breakdown, home screen widget.

Not yet implemented (Phase 2): streaks, weekly digest, focus mode, gentle nudges, local CSV/JSON export.
