package com.screenbuddy.app.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "screenbuddy_settings")

class SettingsRepository(private val context: Context) {

    private object Keys {
        val DAILY_BUDGET_MS = longPreferencesKey("daily_budget_ms")
        val BUDGET_SET_AT_EPOCH_MS = longPreferencesKey("budget_set_at_epoch_ms")
        val UPDATE_CADENCE_SECONDS = intPreferencesKey("update_cadence_seconds")
        val FOCUS_MODE_ENABLED = booleanPreferencesKey("focus_mode_enabled")
        val FOCUS_START_MINUTE = intPreferencesKey("focus_start_minute")
        val FOCUS_END_MINUTE = intPreferencesKey("focus_end_minute")
        val LAST_WEEKLY_DIGEST_WEEK = stringPreferencesKey("last_weekly_digest_week")
    }

    val dailyBudgetMs: Flow<Long> = context.dataStore.data.map {
        it[Keys.DAILY_BUDGET_MS] ?: DEFAULT_BUDGET_MS
    }

    /** Epoch millis of when the budget was last changed, or null if never explicitly set. */
    val budgetSetAtEpochMs: Flow<Long?> = context.dataStore.data.map { it[Keys.BUDGET_SET_AT_EPOCH_MS] }

    val updateCadenceSeconds: Flow<Int> = context.dataStore.data.map {
        it[Keys.UPDATE_CADENCE_SECONDS] ?: DEFAULT_CADENCE_SECONDS
    }

    /** Manual on/off toggle. When on, notifications and nudges are silenced regardless of time. */
    val focusModeEnabled: Flow<Boolean> = context.dataStore.data.map {
        it[Keys.FOCUS_MODE_ENABLED] ?: false
    }

    /** Optional declared quiet block, in minutes since midnight (e.g. 9*60 to 17*60 for work hours). */
    val focusStartMinute: Flow<Int?> = context.dataStore.data.map { it[Keys.FOCUS_START_MINUTE] }
    val focusEndMinute: Flow<Int?> = context.dataStore.data.map { it[Keys.FOCUS_END_MINUTE] }

    val lastWeeklyDigestWeek: Flow<String?> = context.dataStore.data.map { it[Keys.LAST_WEEKLY_DIGEST_WEEK] }

    /**
     * Only actually changes the budget if the previous value is unset or at least
     * WEEKLY_LOCK_MS old — the budget is meant to be a weekly commitment, not
     * something adjusted on the fly whenever it's inconvenient. Returns whether
     * the change was applied.
     */
    suspend fun setDailyBudgetMs(ms: Long): Boolean {
        var applied = false
        context.dataStore.edit { prefs ->
            val lastSet = prefs[Keys.BUDGET_SET_AT_EPOCH_MS]
            val now = System.currentTimeMillis()
            if (lastSet == null || now - lastSet >= WEEKLY_LOCK_MS) {
                prefs[Keys.DAILY_BUDGET_MS] = ms
                prefs[Keys.BUDGET_SET_AT_EPOCH_MS] = now
                applied = true
            }
        }
        return applied
    }

    suspend fun setUpdateCadenceSeconds(seconds: Int) {
        context.dataStore.edit { it[Keys.UPDATE_CADENCE_SECONDS] = seconds }
    }

    suspend fun setFocusModeEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.FOCUS_MODE_ENABLED] = enabled }
    }

    suspend fun setFocusWindow(startMinute: Int?, endMinute: Int?) {
        context.dataStore.edit {
            if (startMinute != null) it[Keys.FOCUS_START_MINUTE] = startMinute else it.remove(Keys.FOCUS_START_MINUTE)
            if (endMinute != null) it[Keys.FOCUS_END_MINUTE] = endMinute else it.remove(Keys.FOCUS_END_MINUTE)
        }
    }

    suspend fun setLastWeeklyDigestWeek(week: String) {
        context.dataStore.edit { it[Keys.LAST_WEEKLY_DIGEST_WEEK] = week }
    }

    companion object {
        const val DEFAULT_BUDGET_MS = 3 * 60 * 60 * 1000L // 3 hours
        const val DEFAULT_CADENCE_SECONDS = 60
        const val WEEKLY_LOCK_MS = 7 * 24 * 60 * 60 * 1000L
    }
}
