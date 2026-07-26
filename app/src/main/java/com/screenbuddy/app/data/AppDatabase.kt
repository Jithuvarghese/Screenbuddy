package com.screenbuddy.app.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [DailySummary::class, AppUsage::class, SettingEntry::class, NudgedApp::class],
    version = 2,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun dailySummaryDao(): DailySummaryDao
    abstract fun appUsageDao(): AppUsageDao
    abstract fun settingsDao(): SettingsDao
    abstract fun nudgedAppDao(): NudgedAppDao

    companion object {
        @Volatile
        private var instance: AppDatabase? = null

        private val MIGRATION_1_2 = object : androidx.room.migration.Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `nudged_apps` (`date` TEXT NOT NULL, `packageName` TEXT NOT NULL, PRIMARY KEY(`date`, `packageName`))"
                )
            }
        }

        fun getInstance(context: Context): AppDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "screenbuddy.db"
                ).addMigrations(MIGRATION_1_2).build().also { instance = it }
            }
    }
}
