package com.screenbuddy.app.data

import com.screenbuddy.app.util.DateUtil

/**
 * Consecutive days under budget, counting backward from today. Walks actual
 * calendar dates (not just existing rows) so a day with no tracked usage at
 * all breaks the streak rather than being silently skipped. Today itself only
 * ever adds to the streak (if already under budget) and never breaks it,
 * since the day isn't over yet.
 */
object StreakCalculator {

    suspend fun currentStreak(dao: DailySummaryDao, today: String, maxLookbackDays: Int = 365): Int {
        val history = dao.getBefore(today).associateBy { it.date }
        val todaySummary = dao.getForDate(today)

        val datesOldestFirst = DateUtil.lastNDays(maxLookbackDays + 1) // includes today
        val datesNewestFirst = datesOldestFirst.asReversed()

        var streak = 0
        for ((index, date) in datesNewestFirst.withIndex()) {
            val summary = if (index == 0) todaySummary else history[date]
            val underBudget = summary != null && summary.budgetMs > 0 && summary.totalMs <= summary.budgetMs

            if (index == 0) {
                if (underBudget) streak++
                continue
            }
            if (underBudget) streak++ else break
        }
        return streak
    }
}
