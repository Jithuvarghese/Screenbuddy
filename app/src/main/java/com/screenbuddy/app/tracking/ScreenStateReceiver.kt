package com.screenbuddy.app.tracking

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat

/**
 * Gates all tracking activity to screen-on time: starts the foreground service on
 * SCREEN_ON, stops it on SCREEN_OFF so there is zero background counting/polling
 * while the screen is off (the single biggest battery lever per the spec).
 */
class ScreenStateReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_SCREEN_ON -> {
                ContextCompat.startForegroundService(
                    context,
                    Intent(context, ScreenTimeService::class.java).setAction(ScreenTimeService.ACTION_SCREEN_ON)
                )
            }
            Intent.ACTION_SCREEN_OFF -> {
                ContextCompat.startForegroundService(
                    context,
                    Intent(context, ScreenTimeService::class.java).setAction(ScreenTimeService.ACTION_SCREEN_OFF)
                )
            }
            Intent.ACTION_USER_PRESENT -> {
                ContextCompat.startForegroundService(
                    context,
                    Intent(context, ScreenTimeService::class.java).setAction(ScreenTimeService.ACTION_USER_PRESENT)
                )
            }
        }
    }
}
