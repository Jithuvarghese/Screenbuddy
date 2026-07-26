package com.screenbuddy.app.tracking

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.os.Build
import android.os.Process
import com.screenbuddy.app.util.DateUtil

data class AppUsageResult(
    val packageName: String,
    val durationMs: Long
)

class UsageStatsRepository(private val context: Context) {

    private val usageStatsManager: UsageStatsManager
        get() = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager

    fun hasUsageAccess(): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = appOps.unsafeCheckOpNoThrow(
            AppOpsManager.OPSTR_GET_USAGE_STATS,
            Process.myUid(),
            context.packageName
        )
        return mode == AppOpsManager.MODE_ALLOWED
    }

    /**
     * Aggregates true per-app foreground time since the start of today by walking
     * UsageEvents rather than queryUsageStats, since the latter buckets awkwardly
     * around the query boundary and can double count/under count partial sessions.
     */
    fun queryTodayUsage(): List<AppUsageResult> {
        val startTime = DateUtil.startOfDayMillis()
        val endTime = System.currentTimeMillis()

        val events = usageStatsManager.queryEvents(startTime, endTime)
        val lastResumeTime = mutableMapOf<String, Long>()
        val totals = mutableMapOf<String, Long>()

        val event = UsageEvents.Event()
        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            when (event.eventType) {
                UsageEvents.Event.MOVE_TO_FOREGROUND, UsageEvents.Event.ACTIVITY_RESUMED -> {
                    lastResumeTime[event.packageName] = event.timeStamp
                }
                UsageEvents.Event.MOVE_TO_BACKGROUND, UsageEvents.Event.ACTIVITY_PAUSED -> {
                    val resumed = lastResumeTime.remove(event.packageName)
                    if (resumed != null && event.timeStamp > resumed) {
                        totals[event.packageName] =
                            (totals[event.packageName] ?: 0L) + (event.timeStamp - resumed)
                    }
                }
            }
        }
        // Any apps still in the foreground at query time: count up to now.
        for ((pkg, resumed) in lastResumeTime) {
            if (endTime > resumed) {
                totals[pkg] = (totals[pkg] ?: 0L) + (endTime - resumed)
            }
        }

        return totals
            .filterKeys { it != context.packageName }
            .map { (pkg, duration) -> AppUsageResult(pkg, duration) }
            .sortedByDescending { it.durationMs }
    }

    fun totalTodayMs(): Long = queryTodayUsage().sumOf { it.durationMs }

    fun currentForegroundApp(): String? {
        val startTime = System.currentTimeMillis() - 60_000
        val events = usageStatsManager.queryEvents(startTime, System.currentTimeMillis())
        var lastForeground: String? = null
        val event = UsageEvents.Event()
        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            when (event.eventType) {
                UsageEvents.Event.MOVE_TO_FOREGROUND, UsageEvents.Event.ACTIVITY_RESUMED ->
                    lastForeground = event.packageName
                UsageEvents.Event.MOVE_TO_BACKGROUND, UsageEvents.Event.ACTIVITY_PAUSED ->
                    if (event.packageName == lastForeground) lastForeground = null
            }
        }
        return lastForeground
    }

    fun appLabel(packageName: String): String {
        return try {
            val pm = context.packageManager
            pm.getApplicationLabel(getApplicationInfoCompat(packageName)).toString()
        } catch (e: PackageManager.NameNotFoundException) {
            packageName
        }
    }

    @Suppress("DEPRECATION")
    private fun getApplicationInfoCompat(packageName: String): ApplicationInfo {
        val pm = context.packageManager
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getApplicationInfo(packageName, PackageManager.ApplicationInfoFlags.of(0))
        } else {
            pm.getApplicationInfo(packageName, 0)
        }
    }

    fun appIcon(packageName: String): Drawable? {
        return try {
            context.packageManager.getApplicationIcon(packageName)
        } catch (e: PackageManager.NameNotFoundException) {
            null
        }
    }
}
