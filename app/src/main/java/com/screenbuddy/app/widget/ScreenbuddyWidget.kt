package com.screenbuddy.app.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.screenbuddy.app.data.SettingsRepository
import com.screenbuddy.app.tracking.UsageStatsRepository
import com.screenbuddy.app.ui.MainActivity
import com.screenbuddy.app.util.DateUtil
import kotlinx.coroutines.flow.first

class ScreenbuddyWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val usageStatsRepository = UsageStatsRepository(context)
        val settingsRepository = SettingsRepository(context)

        val totalMs = if (usageStatsRepository.hasUsageAccess()) {
            usageStatsRepository.totalTodayMs()
        } else 0L
        val budgetMs = settingsRepository.dailyBudgetMs.first()

        provideContent {
            WidgetContent(totalMs = totalMs, budgetMs = budgetMs)
        }
    }
}

@Composable
private fun WidgetContent(totalMs: Long, budgetMs: Long) {
    val safeBudget = if (budgetMs <= 0) SettingsRepository.DEFAULT_BUDGET_MS else budgetMs
    val percent = ((totalMs.toDouble() / safeBudget.toDouble()) * 100).toInt().coerceIn(0, 100)

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(ColorProvider(Color(0xFF2AB6C4)))
            .padding(12.dp)
            .clickable(actionStartActivity<MainActivity>()),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = DateUtil.formatDuration(totalMs),
            style = TextStyle(
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp,
                color = ColorProvider(Color.White)
            )
        )
        Text(
            text = "$percent% of budget",
            style = TextStyle(
                fontSize = 12.sp,
                color = ColorProvider(Color.White)
            )
        )
    }
}

class ScreenbuddyWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = ScreenbuddyWidget()
}
