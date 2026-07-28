package com.screenbuddy.app.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.screenbuddy.app.R
import com.screenbuddy.app.data.AppDatabase
import com.screenbuddy.app.data.SettingsRepository
import com.screenbuddy.app.data.StreakCalculator
import com.screenbuddy.app.tracking.UsageStatsRepository
import com.screenbuddy.app.ui.theme.LocalPulseColors
import com.screenbuddy.app.util.BudgetColorStage
import com.screenbuddy.app.util.DateUtil
import kotlinx.coroutines.delay

private enum class UsageRange { TODAY, WEEK }

private data class UsageRow(val packageName: String, val durationMs: Long)

@Composable
fun DashboardScreen(
    database: AppDatabase,
    usageStatsRepository: UsageStatsRepository,
    settingsRepository: SettingsRepository,
    hasUsageAccess: Boolean,
    onRequestUsageAccess: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val today = remember { DateUtil.today() }
    val budgetMs by settingsRepository.dailyBudgetMs.collectAsState(initial = SettingsRepository.DEFAULT_BUDGET_MS)

    var totalMs by remember { mutableStateOf(0L) }
    var pickups by remember { mutableStateOf(0) }
    var topAppsToday by remember { mutableStateOf(listOf<UsageRow>()) }
    var topAppsWeek by remember { mutableStateOf(listOf<UsageRow>()) }
    var streak by remember { mutableStateOf(0) }
    var range by remember { mutableStateOf(UsageRange.TODAY) }

    LaunchedEffect(hasUsageAccess) {
        while (true) {
            if (hasUsageAccess) {
                val results = usageStatsRepository.queryTodayUsage()
                totalMs = results.sumOf { it.durationMs }
            }
            val summary = database.dailySummaryDao().getForDate(today)
            pickups = summary?.pickups ?: 0
            topAppsToday = database.appUsageDao().getTopForDate(today, 5)
                .map { UsageRow(it.packageName, it.durationMs) }
            val weekDates = DateUtil.lastNDays(7)
            topAppsWeek = database.appUsageDao().getTopForRange(weekDates.first(), weekDates.last(), 5)
                .map { UsageRow(it.packageName, it.durationMs) }
            streak = StreakCalculator.currentStreak(database.dailySummaryDao(), today)
            delay(5000)
        }
    }

    val topApps = if (range == UsageRange.TODAY) topAppsToday else topAppsWeek

    val safeBudget = if (budgetMs <= 0) SettingsRepository.DEFAULT_BUDGET_MS else budgetMs
    val progress = (totalMs.toFloat() / safeBudget.toFloat()).coerceIn(0f, 1f)
    val rawPercent = ((totalMs.toDouble() / safeBudget.toDouble()) * 100).toInt()
    val overBudget = totalMs > safeBudget
    val pulse = LocalPulseColors.current
    val budgetStage = BudgetColorStage.forPercent(rawPercent)
    val ringColor = when (budgetStage) {
        BudgetColorStage.BLUE -> MaterialTheme.colorScheme.primary
        BudgetColorStage.YELLOW -> pulse.warning
        BudgetColorStage.ORANGE -> pulse.orange
        BudgetColorStage.RED -> pulse.danger
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
    ) {
        Spacer(modifier = Modifier.height(20.dp))

        TopBar(onOpenSettings = onOpenSettings)

        Spacer(modifier = Modifier.height(8.dp))

        if (!hasUsageAccess) {
            Spacer(modifier = Modifier.height(16.dp))
            UsageAccessCard(onRequestUsageAccess = onRequestUsageAccess)
        }

        Spacer(modifier = Modifier.height(28.dp))

        HeroRing(
            totalMs = totalMs,
            budgetMs = safeBudget,
            progress = progress,
            ringColor = ringColor,
            overBudget = overBudget
        )

        Spacer(modifier = Modifier.height(28.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            StatCard(
                modifier = Modifier.weight(1f),
                iconRes = R.drawable.ic_pickups,
                iconTint = pulse.warning,
                value = pickups.toString(),
                label = "Pickups"
            )
            StatCard(
                modifier = Modifier.weight(1f),
                iconRes = R.drawable.ic_budget,
                iconTint = MaterialTheme.colorScheme.primary,
                value = "${(progress * 100).toInt()}%",
                label = "Of budget"
            )
            StatCard(
                modifier = Modifier.weight(1f),
                iconRes = R.drawable.ic_streak,
                iconTint = MaterialTheme.colorScheme.secondary,
                value = streak.toString(),
                label = "Day streak"
            )
        }

        Spacer(modifier = Modifier.height(28.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "TOP APPS",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            RangeToggle(range = range, onRangeChange = { range = it })
        }
        Spacer(modifier = Modifier.height(10.dp))

        if (topApps.isEmpty()) {
            EmptyAppsCard(range = range)
        } else {
            val maxDuration = topApps.first().durationMs.coerceAtLeast(1L)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(MaterialTheme.colorScheme.surface)
            ) {
                topApps.forEachIndexed { index, usage ->
                    AppUsageRow(
                        label = usageStatsRepository.appLabel(usage.packageName),
                        packageName = usage.packageName,
                        durationMs = usage.durationMs,
                        fraction = usage.durationMs.toFloat() / maxDuration.toFloat(),
                        usageStatsRepository = usageStatsRepository,
                        showDivider = index != topApps.lastIndex
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(32.dp))
    }
}

@Composable
private fun TopBar(onOpenSettings: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column {
            Text(
                text = "Screenbuddy",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = DateUtil.today(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        IconButton(
            onClick = onOpenSettings,
            modifier = Modifier
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Icon(
                imageVector = Icons.Filled.Settings,
                contentDescription = "Settings",
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun RangeToggle(range: UsageRange, onRangeChange: (UsageRange) -> Unit) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(3.dp)
    ) {
        listOf(UsageRange.TODAY to "Today", UsageRange.WEEK to "Week").forEach { (value, label) ->
            val selected = range == value
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (selected) MaterialTheme.colorScheme.primary else Color.Transparent)
                    .clickable { onRangeChange(value) }
                    .padding(horizontal = 14.dp, vertical = 6.dp)
            ) {
                Text(
                    label,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                    color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun UsageAccessCard(onRequestUsageAccess: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(MaterialTheme.colorScheme.primaryContainer)
            .padding(18.dp)
    ) {
        Text(
            "Usage access needed",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onPrimaryContainer
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            "Screenbuddy reads screen time from Android's built-in Usage Access API — no accessibility service, nothing ever leaves your device.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(14.dp))
        Button(
            onClick = onRequestUsageAccess,
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
        ) {
            Text("Grant access")
        }
    }
}

@Composable
private fun HeroRing(
    totalMs: Long,
    budgetMs: Long,
    progress: Float,
    ringColor: Color,
    overBudget: Boolean
) {
    val animatedProgress by animateFloatAsState(
        targetValue = progress,
        animationSpec = tween(durationMillis = 900),
        label = "ringProgress"
    )

    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Box(
            modifier = Modifier.size(240.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.size(240.dp)) {
                val stroke = Stroke(width = 18.dp.toPx(), cap = StrokeCap.Round)
                drawArc(
                    color = ringColor.copy(alpha = 0.12f),
                    startAngle = -90f,
                    sweepAngle = 360f,
                    useCenter = false,
                    style = stroke,
                    size = Size(size.width, size.height)
                )
                drawArc(
                    brush = Brush.sweepGradient(listOf(ringColor.copy(alpha = 0.55f), ringColor)),
                    startAngle = -90f,
                    sweepAngle = 360f * animatedProgress,
                    useCenter = false,
                    style = stroke,
                    size = Size(size.width, size.height)
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = DateUtil.formatDuration(totalMs),
                    fontSize = 38.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = if (overBudget) "over your ${DateUtil.formatDuration(budgetMs)} goal" else "of ${DateUtil.formatDuration(budgetMs)} goal",
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (overBudget) ringColor else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun StatCard(
    modifier: Modifier = Modifier,
    iconRes: Int,
    iconTint: Color,
    value: String,
    label: String
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(16.dp)
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(iconTint.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(id = iconRes),
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(18.dp)
            )
        }
        Spacer(modifier = Modifier.height(12.dp))
        Text(value, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun EmptyAppsCard(range: UsageRange) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            if (range == UsageRange.TODAY) "No usage recorded yet today." else "No usage recorded this week yet.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun AppUsageRow(
    label: String,
    packageName: String,
    durationMs: Long,
    fraction: Float,
    usageStatsRepository: UsageStatsRepository,
    showDivider: Boolean
) {
    Column(modifier = Modifier.padding(horizontal = 16.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AppIcon(packageName = packageName, usageStatsRepository = usageStatsRepository, size = 38.dp)
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    label,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(fraction.coerceIn(0.03f, 1f))
                            .height(4.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(MaterialTheme.colorScheme.primary)
                    )
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                DateUtil.formatDuration(durationMs),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (showDivider) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
            )
        }
    }
}
