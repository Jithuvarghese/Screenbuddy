package com.screenbuddy.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface DailySummaryDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(summary: DailySummary)

    @Query("SELECT * FROM daily_summary WHERE date = :date LIMIT 1")
    suspend fun getForDate(date: String): DailySummary?

    @Query("SELECT * FROM daily_summary WHERE date = :date LIMIT 1")
    fun observeForDate(date: String): Flow<DailySummary?>

    @Query("SELECT * FROM daily_summary ORDER BY date DESC LIMIT :days")
    suspend fun getRecent(days: Int): List<DailySummary>

    @Query("UPDATE daily_summary SET pickups = pickups + 1 WHERE date = :date")
    suspend fun incrementPickups(date: String)

    @Query("INSERT OR IGNORE INTO daily_summary (date, totalMs, pickups, budgetMs) VALUES (:date, 0, 0, :budgetMs)")
    suspend fun ensureRow(date: String, budgetMs: Long)

    @Query("SELECT * FROM daily_summary WHERE date < :date ORDER BY date DESC")
    suspend fun getBefore(date: String): List<DailySummary>
}

@Dao
interface AppUsageDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(usage: AppUsage)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(usages: List<AppUsage>)

    @Query("SELECT * FROM app_usage WHERE date = :date ORDER BY durationMs DESC LIMIT :limit")
    fun observeTopForDate(date: String, limit: Int): Flow<List<AppUsage>>

    @Query("SELECT * FROM app_usage WHERE date = :date ORDER BY durationMs DESC LIMIT :limit")
    suspend fun getTopForDate(date: String, limit: Int): List<AppUsage>

    @Query("SELECT * FROM app_usage WHERE date BETWEEN :startDate AND :endDate")
    suspend fun getForRange(startDate: String, endDate: String): List<AppUsage>

    @Query(
        """
        SELECT packageName, SUM(durationMs) as durationMs
        FROM app_usage
        WHERE date BETWEEN :startDate AND :endDate
        GROUP BY packageName
        ORDER BY durationMs DESC
        LIMIT :limit
        """
    )
    suspend fun getTopForRange(startDate: String, endDate: String, limit: Int): List<AppUsageAggregate>
}

@Dao
interface SettingsDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: SettingEntry)

    @Query("SELECT * FROM settings WHERE key = :key LIMIT 1")
    suspend fun get(key: String): SettingEntry?

    @Query("SELECT * FROM settings WHERE key = :key LIMIT 1")
    fun observe(key: String): Flow<SettingEntry?>
}

@Dao
interface NudgedAppDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(entry: NudgedApp)

    @Query("SELECT EXISTS(SELECT 1 FROM nudged_apps WHERE date = :date AND packageName = :packageName)")
    suspend fun wasNudgedToday(date: String, packageName: String): Boolean

    @Query("DELETE FROM nudged_apps WHERE date < :cutoffDate")
    suspend fun deleteOlderThan(cutoffDate: String)
}
