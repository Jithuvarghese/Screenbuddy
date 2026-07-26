package com.screenbuddy.app

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import com.screenbuddy.app.data.AppDatabase
import com.screenbuddy.app.tracking.ScreenStateReceiver
import com.screenbuddy.app.tracking.WeeklyDigestScheduler

class ScreenbuddyApp : Application() {

    val database: AppDatabase by lazy { AppDatabase.getInstance(this) }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannels()
        WeeklyDigestScheduler.schedule(this)
        registerScreenStateReceiver()
    }

    /**
     * SCREEN_ON/SCREEN_OFF/USER_PRESENT are implicit broadcasts and can only be
     * observed via a dynamically registered receiver on API 26+ — none of the three
     * are on Android's manifest-registration exemption list, so a manifest
     * <receiver> declaration is silently ignored by the OS for all of them.
     * Registered once here since the Application instance lives as long as the
     * process does.
     */
    private fun registerScreenStateReceiver() {
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_USER_PRESENT)
        }
        registerReceiver(ScreenStateReceiver(), filter)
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
