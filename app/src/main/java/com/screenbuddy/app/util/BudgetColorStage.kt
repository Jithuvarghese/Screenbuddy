package com.screenbuddy.app.util

/**
 * The four budget-progress color stages shared between the dashboard's ring
 * chart and the live notification's progress bar, so both always agree on
 * what "getting close to budget" looks like: blue -> yellow -> orange -> red.
 */
enum class BudgetColorStage {
    BLUE, YELLOW, ORANGE, RED;

    companion object {
        /** [percent] is 0-100+ (values above 100 are clamped to the RED stage). */
        fun forPercent(percent: Int): BudgetColorStage = when {
            percent >= 100 -> RED
            percent >= 75 -> ORANGE
            percent >= 50 -> YELLOW
            else -> BLUE
        }
    }
}
