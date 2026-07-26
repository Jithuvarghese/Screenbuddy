package com.screenbuddy.app.tracking

import com.screenbuddy.app.data.SettingsRepository
import com.screenbuddy.app.util.DateUtil
import kotlinx.coroutines.flow.first

/** Whether nudges/insights should be silenced right now, per the Focus Mode toggle/window. */
object FocusModeGate {

    suspend fun isActive(settingsRepository: SettingsRepository): Boolean {
        if (settingsRepository.focusModeEnabled.first()) return true

        val start = settingsRepository.focusStartMinute.first()
        val end = settingsRepository.focusEndMinute.first()
        if (start == null || end == null) return false

        val now = DateUtil.currentMinuteOfDay()
        return if (start <= end) {
            now in start until end
        } else {
            // Window wraps past midnight, e.g. 22:00-06:00.
            now >= start || now < end
        }
    }
}
