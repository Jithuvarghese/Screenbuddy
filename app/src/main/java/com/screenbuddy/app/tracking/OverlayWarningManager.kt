package com.screenbuddy.app.tracking

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.WindowManager
import android.widget.TextView
import com.screenbuddy.app.R
import com.screenbuddy.app.util.DateUtil

/**
 * Shows a small non-blocking overlay card ("Used Instagram for 10m") on top of
 * whatever app is currently in the foreground, similar to OnePlus's Zen Space
 * continuous-use warnings. Requires the "display over other apps" permission —
 * if it isn't granted, callers should fall back to a notification instead.
 *
 * [show] and [dismiss] are safe to call from any thread: both hop to the main
 * thread internally, since inflating/attaching/detaching views must only ever
 * happen on the thread that owns the view hierarchy (the main thread here).
 */
class OverlayWarningManager(val context: Context) {

    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val handler = Handler(Looper.getMainLooper())
    private var currentView: View? = null
    private var autoDismissRunnable: Runnable? = null

    fun show(appLabel: String, continuousDurationMs: Long) {
        runOnMain { showOnMainThread(appLabel, continuousDurationMs) }
    }

    fun dismiss() {
        runOnMain { dismissOnMainThread() }
    }

    private fun runOnMain(block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            block()
        } else {
            handler.post(block)
        }
    }

    @SuppressLint("InflateParams")
    private fun showOnMainThread(appLabel: String, continuousDurationMs: Long) {
        if (!OverlayPermission.isGranted(context)) return

        dismissOnMainThread()

        val view = LayoutInflater.from(context).inflate(R.layout.overlay_usage_warning, null)
        view.findViewById<TextView>(R.id.overlay_title).text =
            "Used $appLabel for ${DateUtil.formatDuration(continuousDurationMs)}"
        view.findViewById<TextView>(R.id.overlay_subtitle).text = "Just a heads up — no action needed"
        view.findViewById<View>(R.id.overlay_dismiss).setOnClickListener { dismissOnMainThread() }

        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = 80
        }

        try {
            windowManager.addView(view, params)
            currentView = view
        } catch (e: Exception) {
            // Covers BadTokenException, IllegalStateException (already added), and
            // OEM-specific overlay failures — none of these should crash the service.
            return
        }

        val runnable = Runnable { dismissOnMainThread() }
        autoDismissRunnable = runnable
        handler.postDelayed(runnable, AUTO_DISMISS_MS)
    }

    private fun dismissOnMainThread() {
        autoDismissRunnable?.let { handler.removeCallbacks(it) }
        autoDismissRunnable = null
        currentView?.let {
            try {
                windowManager.removeView(it)
            } catch (e: IllegalArgumentException) {
                // View was already removed (e.g. dismissed by tap right as auto-dismiss fired).
            }
        }
        currentView = null
    }

    companion object {
        private const val AUTO_DISMISS_MS = 6_000L
    }
}
