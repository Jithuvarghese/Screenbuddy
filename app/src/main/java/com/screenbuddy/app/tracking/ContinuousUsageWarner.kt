package com.screenbuddy.app.tracking

import com.screenbuddy.app.data.SettingsRepository

/**
 * Tracks how long the current foreground app has been continuously in the
 * foreground and triggers a warning at FIRST_WARNING_MS, then every
 * REPEAT_INTERVAL_MS after that (10m, 15m, 20m, 25m...), resetting whenever
 * the foreground app changes. This is a session concept — switching away and
 * back resets the clock, matching how OnePlus's Zen Space continuous-use
 * warnings behave.
 */
class ContinuousUsageWarner(
    private val overlayWarningManager: OverlayWarningManager,
    private val usageStatsRepository: UsageStatsRepository
) {
    private var sessionPackage: String? = null
    private var sessionStartMs: Long = 0L
    private var lastWarnedThresholdMs: Long = 0L

    suspend fun onForegroundAppChanged(currentPackage: String?, nowMs: Long, settingsRepository: SettingsRepository) {
        if (currentPackage != sessionPackage) {
            sessionPackage = currentPackage
            sessionStartMs = nowMs
            lastWarnedThresholdMs = 0L
            return
        }

        val pkg = currentPackage ?: return
        if (FocusModeGate.isActive(settingsRepository)) return
        if (!OverlayPermission.isGranted(overlayWarningManager.context)) return

        val continuousMs = nowMs - sessionStartMs
        if (continuousMs < FIRST_WARNING_MS) return

        val elapsedSinceFirst = continuousMs - FIRST_WARNING_MS
        val intervalsPassed = elapsedSinceFirst / REPEAT_INTERVAL_MS
        val nextThresholdMs = FIRST_WARNING_MS + intervalsPassed * REPEAT_INTERVAL_MS

        if (nextThresholdMs > lastWarnedThresholdMs) {
            lastWarnedThresholdMs = nextThresholdMs
            val label = usageStatsRepository.appLabel(pkg)
            overlayWarningManager.show(label, nextThresholdMs)
        }
    }

    companion object {
        private const val FIRST_WARNING_MS = 10 * 60 * 1000L
        private const val REPEAT_INTERVAL_MS = 5 * 60 * 1000L
    }
}
