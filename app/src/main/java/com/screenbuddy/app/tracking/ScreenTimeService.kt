package com.screenbuddy.app.tracking

import android.Manifest
import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.widget.RemoteViews
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.screenbuddy.app.R
import com.screenbuddy.app.ScreenbuddyApp
import com.screenbuddy.app.data.AppDatabase
import com.screenbuddy.app.data.AppUsage
import com.screenbuddy.app.data.DailySummary
import com.screenbuddy.app.data.SettingsRepository
import com.screenbuddy.app.ui.MainActivity
import com.screenbuddy.app.util.BudgetColorStage
import com.screenbuddy.app.util.DateUtil
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Minimal foreground service that runs only while the screen is on. It keeps a
 * lightweight local tick for the notification redraw and periodically reconciles
 * against UsageStatsManager (source of truth) for the true daily total and
 * per-app breakdown, per the spec's battery model.
 */
class ScreenTimeService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val handler = Handler(Looper.getMainLooper())
    private var reconcileJob: Job? = null
    private var continuousUsageJob: Job? = null

    private lateinit var usageStatsRepository: UsageStatsRepository
    private lateinit var database: AppDatabase
    private lateinit var settingsRepository: SettingsRepository
    private lateinit var nudgeManager: NudgeManager
    private lateinit var overlayWarningManager: OverlayWarningManager
    private lateinit var continuousUsageWarner: ContinuousUsageWarner

    private var currentPackage: String? = null
    private var lastTotalMs = 0L
    private var lastPickups = 0
    private var lastBudgetMs = SettingsRepository.DEFAULT_BUDGET_MS
    private var isTracking = false

    override fun onCreate() {
        super.onCreate()
        usageStatsRepository = UsageStatsRepository(applicationContext)
        database = (application as ScreenbuddyApp).database
        settingsRepository = SettingsRepository(applicationContext)
        nudgeManager = NudgeManager(applicationContext, database, usageStatsRepository)
        overlayWarningManager = OverlayWarningManager(applicationContext)
        continuousUsageWarner = ContinuousUsageWarner(overlayWarningManager, usageStatsRepository)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // Every entry point must call startForeground() promptly regardless of action,
        // since this service is always started via startForegroundService() and Android
        // kills the process if startForeground() isn't reached in time.
        startForeground(NOTIFICATION_ID, buildNotification(lastTotalMs, currentPackage, lastBudgetMs, lastPickups, lastTopApps))
        when (intent?.action) {
            ACTION_SCREEN_ON -> startTracking()
            ACTION_SCREEN_OFF -> stopTracking()
            ACTION_USER_PRESENT -> onPickup()
        }
        return START_NOT_STICKY
    }

    private fun startTracking() {
        isTracking = true
        scheduleReconcileLoop()
        scheduleContinuousUsageLoop()
    }

    private fun stopTracking() {
        isTracking = false
        handler.removeCallbacksAndMessages(null)
        reconcileJob?.cancel()
        reconcileJob = null
        continuousUsageJob?.cancel()
        continuousUsageJob = null
        overlayWarningManager.dismiss()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun onPickup() {
        scope.launch {
            val today = DateUtil.today()
            val budget = settingsRepository.dailyBudgetMs.first()
            database.dailySummaryDao().ensureRow(today, budget)
            database.dailySummaryDao().incrementPickups(today)

            // USER_PRESENT normally arrives after SCREEN_ON already started tracking.
            // If it arrived standalone (tracking not active), don't leave a foreground
            // notification behind — startForeground() above was only to satisfy the
            // startForegroundService() contract for this start command. This must run
            // AFTER the increment above completes, since stopSelf() tears down this
            // service's scope and would cancel the write if it ran first.
            if (!isTracking) {
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        }
    }

    private fun scheduleReconcileLoop() {
        reconcileJob?.cancel()
        reconcileJob = scope.launch {
            while (true) {
                reconcileOnce()
                val cadenceSeconds = settingsRepository.updateCadenceSeconds.first()
                kotlinx.coroutines.delay(cadenceSeconds * 1000L)
            }
        }
    }

    /**
     * Runs independently of the notification reconcile cadence (which can be as
     * coarse as 60s) since detecting 5-minute continuous-use thresholds and app
     * switches needs finer resolution than the notification redraw does.
     */
    private fun scheduleContinuousUsageLoop() {
        continuousUsageJob?.cancel()
        continuousUsageJob = scope.launch {
            while (true) {
                val current = usageStatsRepository.currentForegroundApp()
                continuousUsageWarner.onForegroundAppChanged(current, System.currentTimeMillis(), settingsRepository)
                kotlinx.coroutines.delay(CONTINUOUS_USAGE_POLL_MS)
            }
        }
    }

    private var lastTopApps: List<AppUsage> = emptyList()

    private suspend fun reconcileOnce() {
        val today = DateUtil.today()
        val usageResults = usageStatsRepository.queryTodayUsage()
        val total = usageResults.sumOf { it.durationMs }
        val current = usageStatsRepository.currentForegroundApp()
        val budget = settingsRepository.dailyBudgetMs.first()

        database.dailySummaryDao().ensureRow(today, budget)
        val existing = database.dailySummaryDao().getForDate(today)
        database.dailySummaryDao().upsert(
            (existing ?: DailySummary(today, budgetMs = budget)).copy(totalMs = total, budgetMs = budget)
        )
        database.appUsageDao().upsertAll(
            usageResults.map { AppUsage(today, it.packageName, it.durationMs) }
        )

        lastTotalMs = total
        currentPackage = current
        lastBudgetMs = budget
        lastPickups = database.dailySummaryDao().getForDate(today)?.pickups ?: 0
        lastTopApps = database.appUsageDao().getTopForDate(today, 3)

        val focusModeActive = FocusModeGate.isActive(settingsRepository)
        updateNotification(lastTotalMs, currentPackage, lastBudgetMs, lastPickups, lastTopApps, focusModeActive)

        if (!focusModeActive && current != null) {
            val currentSessionUsage = usageResults.firstOrNull { it.packageName == current }
            if (currentSessionUsage != null) {
                nudgeManager.maybeNudge(current, currentSessionUsage.durationMs)
            }
        }
    }

    private fun updateNotification(
        totalMs: Long,
        currentPackage: String?,
        budgetMs: Long,
        pickups: Int,
        topApps: List<AppUsage>,
        focusModeActive: Boolean
    ) {
        val notification = if (focusModeActive) {
            buildFocusModeNotification()
        } else {
            buildNotification(totalMs, currentPackage, budgetMs, pickups, topApps)
        }
        val hasPermission = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        if (hasPermission) {
            NotificationManagerCompat.from(this).notify(NOTIFICATION_ID, notification)
        }
    }

    private fun buildFocusModeNotification(): Notification {
        val openIntent = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return NotificationCompat.Builder(this, ScreenbuddyApp.LIVE_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(ContextCompat.getColor(this, R.color.pulse_primary))
            .setContentTitle("Screenbuddy — Focus Mode is on")
            .setContentText("Tracking continues quietly. Tap to manage.")
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .setContentIntent(openIntent)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .build()
    }

    private fun buildNotification(
        totalMs: Long,
        currentPackage: String?,
        budgetMs: Long,
        pickups: Int,
        topApps: List<AppUsage>
    ): Notification {
        val safeBudget = if (budgetMs <= 0) SettingsRepository.DEFAULT_BUDGET_MS else budgetMs
        val rawPercent = ((totalMs.toDouble() / safeBudget.toDouble()) * 100).toInt()
        val percent = rawPercent.coerceIn(0, 100)
        val label = currentPackage?.let { usageStatsRepository.appLabel(it) }

        // Progress bar color shifts blue -> yellow -> orange -> red as budget use
        // climbs, matching the dashboard's ring chart. RemoteViews can't recolor a
        // ProgressBar's fill dynamically before API 31, so each stage is a
        // pre-baked layout + progressDrawable pair, picked here instead.
        val stage = BudgetColorStage.forPercent(rawPercent)
        val (collapsedLayout, expandedLayout, stageColorRes) = when (stage) {
            BudgetColorStage.BLUE -> Triple(R.layout.notification_collapsed_blue, R.layout.notification_expanded_blue, R.color.pulse_primary)
            BudgetColorStage.YELLOW -> Triple(R.layout.notification_collapsed_yellow, R.layout.notification_expanded_yellow, R.color.pulse_warning)
            BudgetColorStage.ORANGE -> Triple(R.layout.notification_collapsed_orange, R.layout.notification_expanded_orange, R.color.pulse_orange)
            BudgetColorStage.RED -> Triple(R.layout.notification_collapsed_red, R.layout.notification_expanded_red, R.color.pulse_danger)
        }
        val stageColor = ContextCompat.getColor(this, stageColorRes)

        val collapsed = RemoteViews(packageName, collapsedLayout).apply {
            setTextViewText(R.id.notif_total_time, "${DateUtil.formatDuration(totalMs)} today")
            setTextViewText(R.id.notif_percent, "$percent%")
            setTextColor(R.id.notif_percent, stageColor)
            setProgressBar(R.id.notif_progress, 100, percent, false)
            setTextViewText(
                R.id.notif_subtitle,
                if (label != null) "$label · this session" else "Tap to open Screenbuddy"
            )
        }

        val expanded = RemoteViews(packageName, expandedLayout).apply {
            setTextViewText(R.id.notif_exp_total_time, "${DateUtil.formatDuration(totalMs)} today")
            setTextViewText(
                R.id.notif_exp_current,
                if (label != null) "Currently: $label" else "Screen is on"
            )
            setTextViewText(R.id.notif_exp_percent, "$percent%")
            setTextColor(R.id.notif_exp_percent, stageColor)
            setProgressBar(R.id.notif_exp_progress, 100, percent, false)

            val rowIds = intArrayOf(R.id.notif_app_row_1, R.id.notif_app_row_2, R.id.notif_app_row_3)
            rowIds.forEachIndexed { index, viewId ->
                val app = topApps.getOrNull(index)
                if (app != null) {
                    setViewVisibility(viewId, android.view.View.VISIBLE)
                    val appLabel = usageStatsRepository.appLabel(app.packageName)
                    setTextViewText(viewId, "${index + 1}.  $appLabel  ·  ${DateUtil.formatDuration(app.durationMs)}")
                } else {
                    setViewVisibility(viewId, android.view.View.GONE)
                }
            }
            setTextViewText(R.id.notif_exp_pickups, "$pickups pickup${if (pickups == 1) "" else "s"} today")
        }

        val openIntent = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        return NotificationCompat.Builder(this, ScreenbuddyApp.LIVE_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(stageColor)
            .setContentTitle("Screenbuddy — ${DateUtil.formatDuration(totalMs)} today")
            .setContentText(if (label != null) "$label · this session" else "$percent% of budget")
            .setStyle(NotificationCompat.DecoratedCustomViewStyle())
            .setCustomContentView(collapsed)
            .setCustomBigContentView(expanded)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .setContentIntent(openIntent)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    override fun onBind(intent: Intent?) = null

    override fun onDestroy() {
        super.onDestroy()
        handler.removeCallbacksAndMessages(null)
        reconcileJob?.cancel()
        continuousUsageJob?.cancel()
        overlayWarningManager.dismiss()
    }

    companion object {
        const val ACTION_SCREEN_ON = "com.screenbuddy.app.action.SCREEN_ON"
        const val ACTION_SCREEN_OFF = "com.screenbuddy.app.action.SCREEN_OFF"
        const val ACTION_USER_PRESENT = "com.screenbuddy.app.action.USER_PRESENT"
        const val NOTIFICATION_ID = 1001
        private const val CONTINUOUS_USAGE_POLL_MS = 15_000L
    }
}
