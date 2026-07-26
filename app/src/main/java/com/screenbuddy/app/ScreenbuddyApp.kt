package com.screenbuddy.app

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import com.screenbuddy.app.data.AppDatabase
import com.screenbuddy.app.tracking.WeeklyDigestScheduler

class ScreenbuddyApp : Application() {

    val database: AppDatabase by lazy { AppDatabase.getInstance(this) }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannels()
        WeeklyDigestScheduler.schedule(this)
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java)

            val liveChannel = NotificationChannel(
                LIVE_CHANNEL_ID,
                getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.notification_channel_description)
                setShowBadge(false)
            }

            val insightsChannel = NotificationChannel(
                INSIGHTS_CHANNEL_ID,
                getString(R.string.notification_channel_insights_name),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = getString(R.string.notification_channel_insights_description)
            }

            manager.createNotificationChannels(listOf(liveChannel, insightsChannel))
        }
    }

    companion object {
        const val LIVE_CHANNEL_ID = "screenbuddy_live_channel"
        const val INSIGHTS_CHANNEL_ID = "screenbuddy_insights_channel"
    }
}
