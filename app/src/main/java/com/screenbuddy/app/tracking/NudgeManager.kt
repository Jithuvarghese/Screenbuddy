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
import com.screenbuddy.app.R
import com.screenbuddy.app.ScreenbuddyApp
import com.screenbuddy.app.data.AppDatabase
import com.screenbuddy.app.data.NudgedApp
import com.screenbuddy.app.ui.MainActivity
import com.screenbuddy.app.util.DateUtil

/**
 * Posts a single low-priority "you've spent X on this app today" notification
 * per app per day once it crosses NUDGE_THRESHOLD_MS — no repeats, no blocking,
 * per the spec's "gentle nudge" feature.
 */
class NudgeManager(
    private val context: Context,
    private val database: AppDatabase,
    private val usageStatsRepository: UsageStatsRepository
) {
    suspend fun maybeNudge(packageName: String, durationMs: Long) {
        if (durationMs < NUDGE_THRESHOLD_MS) return

        val today = DateUtil.today()
        val dao = database.nudgedAppDao()
        if (dao.wasNudgedToday(today, packageName)) return

        dao.insert(NudgedApp(today, packageName))
        postNudge(packageName, durationMs)
    }

    private fun postNudge(packageName: String, durationMs: Long) {
        val hasPermission = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        if (!hasPermission) return

        val label = usageStatsRepository.appLabel(packageName)
        val openIntent = PendingIntent.getActivity(
            context, packageName.hashCode(),
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val notification = NotificationCompat.Builder(context, ScreenbuddyApp.INSIGHTS_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(androidx.core.content.ContextCompat.getColor(context, R.color.pulse_primary))
            .setContentTitle("${DateUtil.formatDuration(durationMs)} on $label today")
            .setContentText("Just a heads up — no action needed.")
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setAutoCancel(true)
            .setContentIntent(openIntent)
            .build()

        NotificationManagerCompat.from(context).notify(NUDGE_NOTIFICATION_BASE_ID + packageName.hashCode(), notification)
    }

    companion object {
        const val NUDGE_THRESHOLD_MS = 45 * 60 * 1000L // 45 minutes, per spec example
        private const val NUDGE_NOTIFICATION_BASE_ID = 2_000_000
    }
}
