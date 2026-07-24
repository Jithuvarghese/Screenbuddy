package com.screenbuddy.app.tracking

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.PowerManager
import androidx.core.content.ContextCompat

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return

        val powerManager = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        if (powerManager.isInteractive) {
            ContextCompat.startForegroundService(
                context,
                Intent(context, ScreenTimeService::class.java).setAction(ScreenTimeService.ACTION_SCREEN_ON)
            )
        }
    }
}
