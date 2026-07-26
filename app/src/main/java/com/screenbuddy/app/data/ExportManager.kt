package com.screenbuddy.app.data

import android.content.Context
import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject
import java.io.OutputStreamWriter

enum class ExportFormat { CSV, JSON }

/**
 * Writes daily_summary + app_usage history to a user-picked file via the
 * Storage Access Framework. Purely local — the file is written directly to
 * the URI the user chose in the system file picker, no network involved.
 */
class ExportManager(private val context: Context) {

    suspend fun export(database: AppDatabase, uri: Uri, format: ExportFormat, days: Int = 90) {
        val dates = com.screenbuddy.app.util.DateUtil.lastNDays(days)
        val summaries = dates.mapNotNull { database.dailySummaryDao().getForDate(it) }
        val usageByDate = dates.associateWith { database.appUsageDao().getForRange(it, it) }

        val content = when (format) {
            ExportFormat.CSV -> buildCsv(summaries, usageByDate)
            ExportFormat.JSON -> buildJson(summaries, usageByDate)
        }

        context.contentResolver.openOutputStream(uri)?.use { stream ->
            OutputStreamWriter(stream).use { it.write(content) }
        }
    }

    private fun buildCsv(
        summaries: List<DailySummary>,
        usageByDate: Map<String, List<AppUsage>>
    ): String {
        val sb = StringBuilder()
        sb.appendLine("date,total_ms,pickups,budget_ms,package_name,app_duration_ms")
        for (summary in summaries) {
            val apps = usageByDate[summary.date].orEmpty()
            if (apps.isEmpty()) {
                sb.appendLine("${summary.date},${summary.totalMs},${summary.pickups},${summary.budgetMs},,")
            } else {
                for (app in apps) {
                    sb.appendLine(
                        "${summary.date},${summary.totalMs},${summary.pickups},${summary.budgetMs}," +
                            "${csvEscape(app.packageName)},${app.durationMs}"
                    )
                }
            }
        }
        return sb.toString()
    }

    private fun csvEscape(value: String): String =
        if (value.contains(',') || value.contains('"')) "\"${value.replace("\"", "\"\"")}\"" else value

    private fun buildJson(
        summaries: List<DailySummary>,
        usageByDate: Map<String, List<AppUsage>>
    ): String {
        val root = JSONArray()
        for (summary in summaries) {
            val dayObj = JSONObject()
            dayObj.put("date", summary.date)
            dayObj.put("totalMs", summary.totalMs)
            dayObj.put("pickups", summary.pickups)
            dayObj.put("budgetMs", summary.budgetMs)

            val appsArray = JSONArray()
            for (app in usageByDate[summary.date].orEmpty()) {
                val appObj = JSONObject()
                appObj.put("packageName", app.packageName)
                appObj.put("durationMs", app.durationMs)
                appsArray.put(appObj)
            }
            dayObj.put("apps", appsArray)
            root.put(dayObj)
        }
        return root.toString(2)
    }
}
