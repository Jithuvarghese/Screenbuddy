# PulseTime — Real-Time Screen Time Notification App
### Product & Technical Specification (v1.0)

---

## 1. Elevator Pitch

PulseTime is a lightweight mobile app that shows your **live, running screen time total** as a persistent notification — the number ticks up as you use your phone, so you always know where you stand without opening an app. Beyond the raw number, it turns that awareness into small, non-naggy behavior nudges (budgets, streaks, pickup counts), while being engineered from the ground up to be **battery-neutral** and **fully private** (on-device only, no accounts, no network access).

---

## 2. Problem Statement

Most screen-time tools (native OS dashboards, third-party trackers) share the same flaws:
- You have to **open the app** to see your usage — by the time you check, the damage is done.
- Many rely on **Accessibility Services**, a heavyweight, privacy-invasive permission that can read screen content — overkill for just counting time.
- Constant background polling **drains battery**.
- Many trackers sync to the cloud "for insights," which means your usage data — a decent proxy for your habits, mental state, and schedule — leaves your device.

PulseTime's differentiation: **live visibility, minimal permission footprint, zero data leaves the phone.**

---

## 3. Core Feature: Live Notification

A persistent (ongoing, non-dismissible during active session) notification that shows:

```
📱 PulseTime — 2h 34m today            [███████░░░] 76%
   Currently: Chrome · 4m this session
```

- **Collapsed view:** total time today + mini progress bar toward daily budget.
- **Expanded view:** current app + session time, top 3 apps today, pickups count.
- Updates on a **throttled cadence** (default: every 60 seconds, configurable to 30s), not per-second — screen time awareness doesn't need sub-minute precision, and this is the single biggest battery lever.
- Tapping the notification opens the app to a fuller dashboard; tapping "current app" does nothing (no forced navigation away from what you're doing).

---

## 4. Value-Add Features (Beyond the Counter)

| Feature | Description | Why it matters |
|---|---|---|
| **Daily budget** | User sets a soft daily target (e.g. 3h). Progress bar and notification accent color shift as you approach/exceed it. | Turns a passive number into a goal. |
| **Streaks** | Counts consecutive days under budget. | Small gamification, no shame mechanics. |
| **Pickup counter** | Counts phone unlocks per day. | Often more behavior-revealing than total time — compulsive checking vs. long sessions are different problems. |
| **Per-app breakdown** | Top apps by time today, swipeable to "this week." | Context for *where* the time goes, not just *how much*. |
| **One-time gentle nudges** | A single low-priority notification per app per day when it crosses a threshold (e.g. "45m on Instagram today") — no repeated interruptions, no blocking. | Awareness without nagging or hard blocking (which causes rebound/avoidance behavior). |
| **Weekly digest** | Once a week: average/day, best day, most-used app, trend vs. last week. | Reflection without constant dashboard pressure. |
| **Home screen widget** | Mirrors the live notification number. | Glanceable without pulling down the shade. |
| **Focus Mode toggle** | One tap silences notification + pauses nudges for a declared block (e.g. work hours). | Respects that tracking itself can become a distraction. |
| **Local export** | User-triggered CSV/JSON export to device storage (e.g. Files app / Share sheet). | Data portability without automatic cloud sync. |

**Explicitly NOT included (by design):** hard app blocking/locking, social comparison/leaderboards, cloud accounts, ads, or "insights" that require sending data off-device. These either compromise privacy or belong to a different product category (parental controls / digital-blocking apps).

---

## 5. Platform Architecture

### 5.1 Android

**Data source:** `UsageStatsManager` (system API, part of Android's App Usage Access) — the OS already aggregates per-app foreground time; PulseTime reads it rather than re-measuring it.

**Live session ticking (to avoid polling the system API every second):**
1. Register a `BroadcastReceiver` for `Intent.ACTION_SCREEN_ON` / `ACTION_SCREEN_OFF`.
2. On `SCREEN_ON`: start a lightweight local timer (a simple tick, no sensors) that increments the "current session" display value.
3. On `SCREEN_OFF`: stop the timer immediately — zero background counting while the screen is off.
4. Every 30–60s while screen is on, reconcile the local tick against `queryAndAggregateUsageStats()` to correct for drift and capture true per-app attribution.
5. Notification updates only on that same 30–60s cadence (`NotificationManager.notify()` calls are also non-trivial for battery/system load if fired every second — throttling this is doubly important).

**Foreground service:** A minimal foreground service runs *only while the screen is on*, satisfying Android's requirement for a persistent notification, and is stopped/paused on screen-off to avoid idle wakeups.

**Permissions required:**
- `PACKAGE_USAGE_STATS` (Usage Access — granted via Settings, not a runtime prompt)
- `RECEIVE_BOOT_COMPLETED` (optional, to resume tracking after reboot)
- **No** `INTERNET`, **no** Accessibility Service, **no** location, **no** contacts.

**Why not Accessibility Service:** it's technically capable of reading on-screen content and is flagged heavily by users and app stores as a red flag for trust — unnecessary for simple time aggregation, which `UsageStatsManager` already provides at the OS level.

### 5.2 iOS

iOS deliberately restricts third-party continuous usage tracking — this is an Apple platform constraint, not a PulseTime limitation, and should be communicated transparently to users.

**Realistic approach:**
- Use the **Screen Time API** family: `FamilyControls` (authorization) + `DeviceActivityMonitor` (extension that receives periodic usage-threshold callbacks) + `ManagedSettings` (optional, only if any nudge/limit features are added later).
- Display via a **Live Activity** (Dynamic Island / Lock Screen), updated on the cadence Apple's extension permits (typically every few minutes, not per-minute) — framed to users as "near real-time," not literally live.
- No workaround exists (nor should one be attempted) to bypass these limits — doing so would require private APIs and violate App Store policy.

**Permissions required:**
- Screen Time / Family Controls authorization (system-level consent prompt, explains exactly what's being measured).
- **No** network permission needed.

### 5.3 Cross-platform note
If built with a cross-platform framework (Flutter/React Native), the live-tracking logic must still be implemented via **native platform channels** to each OS's real usage APIs — there is no cross-platform API for this, and faking it with in-app foreground timers alone would only capture time spent inside PulseTime itself, not total device usage.

---

## 6. Battery Optimization Summary

| Technique | Effect |
|---|---|
| Read from OS `UsageStatsManager` instead of custom monitoring | Avoids duplicating work the OS already does |
| Screen on/off receiver gates all activity | Zero polling while screen is off (majority of the day) |
| 30–60s update cadence (not per-second) | Cuts wake-ups and notification redraw cost by ~30-60x |
| Foreground service scoped to screen-on time only | No persistent background service draining idle battery |
| No GPS/network/sensor usage | Removes the most battery-expensive subsystems entirely |
| Batched local DB writes (not per-event) | Reduces disk I/O wake-ups |
| No cloud sync | Removes network radio usage entirely |

---

## 7. Privacy Model

- **On-device only** — all computation and storage happens locally; there is no backend server.
- **No accounts, no login, no user identifiers.**
- **No `INTERNET` permission** on Android by default — the app is architecturally incapable of transmitting data even if compromised.
- **No third-party SDKs** (no analytics, no ad networks, no crash reporters that phone home — if crash reporting is added later, it must be opt-in and disclosed).
- **Minimal permission footprint** — Usage Access (Android) or Screen Time authorization (iOS) only; explicitly avoids Accessibility Service.
- **User-controlled export only** — data leaves the device solely via explicit user action (Share sheet / manual file export), never automatically.
- **Local data at rest:** stored in a local SQLite database; optional encryption (e.g. SQLCipher) for defense-in-depth, though the bigger privacy win is simply never transmitting the data.

---

## 8. Suggested Data Model (local SQLite)

```
daily_summary(date PK, total_ms, pickups, budget_ms)
app_usage(date, package_name, duration_ms, PRIMARY KEY(date, package_name))
settings(key PK, value)
```

Simple, small, and entirely queryable offline for the widget, notification, and weekly digest — no complex schema needed since the OS already does the heavy aggregation.

---

## 9. MVP Scope (Phase 1)

1. Live notification: total time today + progress bar.
2. Daily budget setting.
3. Pickup counter (number of screen unlocks today).
4. Per-app top-3 breakdown (expanded notification + in-app screen).
5. Home screen widget.

**Phase 2:** streaks, weekly digest, focus mode, gentle nudges, local export.

**Explicitly out of scope for v1:** app blocking, social features, any cloud component.

---

## 10. Open Questions / Decisions Needed

- Default update cadence: 30s vs 60s — battery vs. "live" feel tradeoff to user-test.
- Whether iOS Live Activity update frequency (Apple-imposed) will feel "real-time enough" to users, or whether the marketing/UX copy needs to set expectations accordingly.
- Whether to offer an opt-in local encryption toggle or make it default (slight performance cost vs. defense-in-depth).
