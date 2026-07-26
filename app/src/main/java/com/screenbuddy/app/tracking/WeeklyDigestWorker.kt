package com.screenbuddy.app.tracking

import android.Manifest
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.screenbuddy.app.R
import com.screenbuddy.app.ScreenbuddyApp
import com.screenbuddy.app.data.SettingsRepository
import com.screenbuddy.app.ui.MainActivity
import com.screenbuddy.app.util.DateUtil
import kotlinx.coroutines.flow.first

/**
 * Once-a-week summary: average/day, best day, most-used app, trend vs. last
 * week — reflection without constant dashboard pressure, per the spec.
 * Scheduled by [WeeklyDigestScheduler] as a periodic WorkManager job; this
 * worker itself just dedupes against the last week it already posted for.
 */
class WeeklyDigestWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as ScreenbuddyApp
        val settingsRepository = SettingsRepository(applicationContext)

        if (FocusModeGate.isActive(settingsRepository)) return Result.success()

        val currentWeek = DateUtil.currentWeekKey()
        if (settingsRepository.lastWeeklyDigestWeek.first() == currentWeek) return Result.success()

        val thisWeekDates = DateUtil.lastNDays(7)
        val lastWeekDates = DateUtil.lastNDays(14).take(7)

        val dao = app.database.dailySummaryDao()
        val thisWeekSummaries = thisWeekDates.mapNotNull { dao.getForDate(it) }
        val lastWeekSummaries = lastWeekDates.mapNotNull { dao.getForDate(it) }

        if (thisWeekSummaries.isEmpty()) {
            settingsRepository.setLastWeeklyDigestWeek(currentWeek)
            return Result.success()
        }

        val avgMs = thisWeekSummaries.sumOf { it.totalMs } / thisWeekSummaries.size
        val bestDay = thisWeekSummaries.minByOrNull { it.totalMs }
        val lastWeekAvgMs = if (lastWeekSummaries.isNotEmpty()) {
            lastWeekSummaries.sumOf { it.totalMs } / lastWeekSummaries.size
        } else null

        val appUsageDao = app.database.appUsageDao()
        val topApp = appUsageDao.getTopForRange(thisWeekDates.first(), thisWeekDates.last(), 1).firstOrNull()

        val usageStatsRepository = UsageStatsRepository(applicationContext)
        val topAppLabel = topApp?.let { usageStatsRepository.appLabel(it.packageName) }

        postDigest(avgMs, bestDay?.date, lastWeekAvgMs, topAppLabel)
        settingsRepository.setLastWeeklyDigestWeek(currentWeek)
        return Result.success()
    }

    private fun postDigest(avgMs: Long, bestDayDate: String?, lastWeekAvgMs: Long?, topAppLabel: String?) {
        val hasPermission = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(applicationContext, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        if (!hasPermission) return

        val trendText = if (lastWeekAvgMs != null && lastWeekAvgMs > 0) {
            val deltaPercent = (((avgMs - lastWeekAvgMs).toDouble() / lastWeekAvgMs) * 100).toInt()
            when {
                deltaPercent > 0 -> "up $deltaPercent% vs last week"
                deltaPercent < 0 -> "down ${-deltaPercent}% vs last week"
                else -> "same as last week"
            }
        } else null

        val lines = mutableListOf("Average: ${DateUtil.formatDuration(avgMs)}/day")
        if (bestDayDate != null) lines.add("Best day: $bestDayDate")
        if (topAppLabel != null) lines.add("Most used: $topAppLabel")
        if (trendText != null) lines.add(trendText.replaceFirstChar { it.uppercase() })

        val openIntent = PendingIntent.getActivity(
            applicationContext, 0,
            Intent(applicationContext, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val notification = NotificationCompat.Builder(applicationContext, ScreenbuddyApp.INSIGHTS_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(ContextCompat.getColor(applicationContext, R.color.pulse_primary))
            .setContentTitle("Your week in screen time")
            .setStyle(NotificationCompat.BigTextStyle().bigText(lines.joinToString("\n")))
            .setContentText(lines.first())
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(openIntent)
            .build()

        NotificationManagerCompat.from(applicationContext).notify(WEEKLY_DIGEST_NOTIFICATION_ID, notification)
    }

    companion object {
        const val WEEKLY_DIGEST_NOTIFICATION_ID = 3001
    }
}
