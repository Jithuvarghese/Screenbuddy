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
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.screenbuddy.app.data.SettingsRepository
import com.screenbuddy.app.tracking.UsageStatsRepository
import com.screenbuddy.app.ui.MainActivity
import com.screenbuddy.app.util.DateUtil
import kotlinx.coroutines.flow.first

private val BrandTealDark = Color(0xFF17838F)
private val BrandDanger = Color(0xFFF2545B)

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
    val overBudget = totalMs > safeBudget

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .cornerRadius(24.dp)
            .background(ColorProvider(BrandTealDark))
            .padding(16.dp)
            .clickable(actionStartActivity<MainActivity>()),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = DateUtil.formatDuration(totalMs),
            style = TextStyle(
                fontWeight = FontWeight.Bold,
                fontSize = 22.sp,
                color = ColorProvider(Color.White)
            )
        )
        Text(
            text = "today",
            style = TextStyle(
                fontSize = 11.sp,
                color = ColorProvider(Color.White.copy(alpha = 0.75f))
            )
        )

        androidx.glance.layout.Spacer(modifier = GlanceModifier.height(10.dp))

        // Track + fill built from two Boxes since Glance's GlanceModifier has no
        // fillMaxWidth(fraction) overload or Row/Column weight() in this version —
        // the fill width is computed as a fraction of a fixed track width instead
        // of relying on proportional layout.
        val trackWidthDp = 78
        val fillWidthDp = (trackWidthDp * percent / 100).coerceAtLeast(6)
        Box(modifier = GlanceModifier.width(trackWidthDp.dp).height(6.dp)) {
            Box(
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .fillMaxHeight()
                    .cornerRadius(6.dp)
                    .background(ColorProvider(Color.White.copy(alpha = 0.25f)))
            ) {}
            Box(
                modifier = GlanceModifier
                    .fillMaxHeight()
                    .width(fillWidthDp.dp)
                    .cornerRadius(6.dp)
                    .background(ColorProvider(if (overBudget) BrandDanger else Color.White))
            ) {}
        }

        androidx.glance.layout.Spacer(modifier = GlanceModifier.height(6.dp))

        Text(
            text = if (overBudget) "$percent% · over budget" else "$percent% of budget",
            style = TextStyle(
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                color = ColorProvider(Color.White.copy(alpha = 0.9f))
            )
        )
    }
}

class ScreenbuddyWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = ScreenbuddyWidget()
}
