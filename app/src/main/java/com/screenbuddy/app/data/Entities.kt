package com.screenbuddy.app.data

import androidx.room.Entity

@Entity(tableName = "daily_summary", primaryKeys = ["date"])
data class DailySummary(
    val date: String, // yyyy-MM-dd
    val totalMs: Long = 0L,
    val pickups: Int = 0,
    val budgetMs: Long = 0L
)

@Entity(tableName = "app_usage", primaryKeys = ["date", "packageName"])
data class AppUsage(
    val date: String, // yyyy-MM-dd
    val packageName: String,
    val durationMs: Long = 0L
)

@Entity(tableName = "settings", primaryKeys = ["key"])
data class SettingEntry(
    val key: String,
    val value: String
)
