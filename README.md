# Screenbuddy

Live, on-device screen time tracker for Android. Shows a persistent notification with your running screen time total, top apps, budget progress, and pickup count — no cloud, no accounts, no accessibility service. See [pulsetime-app-spec.md](pulsetime-app-spec.md) for the full product spec this implements.

## Features

- **Live notification** — collapsed view (total time + progress bar) and expanded view (current app, top 3 apps, pickups), throttled to a 30s/60s refresh cadence, visible on the lockscreen.
- **Daily budget** — soft target with progress ring/notification accent that shifts as you approach or exceed it.
- **Streaks** — consecutive days spent under budget.
- **Pickup counter** — screen unlocks per day.
- **Per-app breakdown** — top apps today, toggle to this week.
- **Gentle nudges** — a single low-priority notification per app per day once it crosses 45 minutes — no repeats, no blocking.
- **Weekly digest** — a once-a-week notification with average/day, best day, most-used app, and trend vs. last week.
- **Home screen widget** — mirrors the live total.
- **Focus Mode** — one tap silences the live notification and nudges (tracking keeps running quietly); also supports a declared quiet-hours window.
- **Local export** — CSV/JSON export of your history to a file you choose, via the system file picker. Nothing is ever sent automatically.

## Tech stack

- Kotlin, native Android (no cross-platform framework — the spec requires direct `UsageStatsManager`/foreground-service access)
- Jetpack Compose (UI)
- Room (SQLite) for `daily_summary` / `app_usage` / `settings` / `nudged_apps`
- DataStore Preferences for lightweight settings (budget, cadence, Focus Mode)
- WorkManager for the weekly digest job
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
- The service reconciles against the OS on a configurable cadence (default 60s, configurable to 30s in Settings), redraws the notification on that same cadence, and checks per-app nudge thresholds.
- `tracking/FocusModeGate` gates both the live notification content and nudges; `tracking/WeeklyDigestWorker` (scheduled by `WeeklyDigestScheduler` via WorkManager) posts the once-a-week summary.
- `data/StreakCalculator` walks actual calendar dates (not just existing rows) so an untracked day correctly breaks a streak.
- `data/ExportManager` writes CSV/JSON directly to a user-picked `Uri` via the Storage Access Framework.
- `widget/ScreenbuddyWidget` (Glance) mirrors the live total on the home screen.
- No `INTERNET` permission is declared; all storage is local (Room + DataStore).

## Project status

All MVP (Phase 1) and Phase 2 features from the spec are implemented. Explicitly out of scope, per the spec: app blocking, social features, any cloud component.
