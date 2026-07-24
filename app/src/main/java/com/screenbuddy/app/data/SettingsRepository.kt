package com.screenbuddy.app.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "screenbuddy_settings")

class SettingsRepository(private val context: Context) {

    private object Keys {
        val DAILY_BUDGET_MS = longPreferencesKey("daily_budget_ms")
        val UPDATE_CADENCE_SECONDS = intPreferencesKey("update_cadence_seconds")
    }

    val dailyBudgetMs: Flow<Long> = context.dataStore.data.map {
        it[Keys.DAILY_BUDGET_MS] ?: DEFAULT_BUDGET_MS
    }

    val updateCadenceSeconds: Flow<Int> = context.dataStore.data.map {
        it[Keys.UPDATE_CADENCE_SECONDS] ?: DEFAULT_CADENCE_SECONDS
    }

    suspend fun setDailyBudgetMs(ms: Long) {
        context.dataStore.edit { it[Keys.DAILY_BUDGET_MS] = ms }
    }

    suspend fun setUpdateCadenceSeconds(seconds: Int) {
        context.dataStore.edit { it[Keys.UPDATE_CADENCE_SECONDS] = seconds }
    }

    companion object {
        const val DEFAULT_BUDGET_MS = 3 * 60 * 60 * 1000L // 3 hours
        const val DEFAULT_CADENCE_SECONDS = 60
    }
}
