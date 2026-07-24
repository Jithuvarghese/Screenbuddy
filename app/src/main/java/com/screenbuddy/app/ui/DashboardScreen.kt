package com.screenbuddy.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.screenbuddy.app.data.AppDatabase
import com.screenbuddy.app.data.AppUsage
import com.screenbuddy.app.data.SettingsRepository
import com.screenbuddy.app.tracking.UsageStatsRepository
import com.screenbuddy.app.util.DateUtil
import kotlinx.coroutines.delay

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
    var topApps by remember { mutableStateOf(listOf<AppUsage>()) }

    LaunchedEffect(hasUsageAccess) {
        while (true) {
            if (hasUsageAccess) {
                val results = usageStatsRepository.queryTodayUsage()
                totalMs = results.sumOf { it.durationMs }
            }
            val summary = database.dailySummaryDao().getForDate(today)
            pickups = summary?.pickups ?: 0
            topApps = database.appUsageDao().getTopForDate(today, 3)
            delay(5000)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Screenbuddy",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold
            )
            TextButton(onClick = onOpenSettings) { Text("Settings") }
        }

        Spacer(modifier = Modifier.height(24.dp))

        if (!hasUsageAccess) {
            Card(modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp)) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Usage access needed", fontWeight = FontWeight.Bold)
                    Text("Screenbuddy reads screen time from Android's built-in Usage Access API — no accessibility service, nothing leaves your device.")
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(onClick = onRequestUsageAccess) { Text("Grant Usage Access") }
                }
            }
        }

        Text(
            text = DateUtil.formatDuration(totalMs),
            style = MaterialTheme.typography.displayLarge,
            fontWeight = FontWeight.Bold
        )
        Text(text = "today", style = MaterialTheme.typography.bodyLarge)

        Spacer(modifier = Modifier.height(16.dp))

        val safeBudget = if (budgetMs <= 0) SettingsRepository.DEFAULT_BUDGET_MS else budgetMs
        val progress = (totalMs.toFloat() / safeBudget.toFloat()).coerceIn(0f, 1f)
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
                .clip(RoundedCornerShape(8.dp))
        )
        Text(
            text = "${DateUtil.formatDuration(totalMs)} of ${DateUtil.formatDuration(safeBudget)} budget",
            style = MaterialTheme.typography.bodySmall
        )

        Spacer(modifier = Modifier.height(24.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            StatTile(label = "Pickups today", value = pickups.toString())
        }

        Spacer(modifier = Modifier.height(24.dp))

        Text(
            text = "Top apps today",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(8.dp))

        if (topApps.isEmpty()) {
            Text("No usage recorded yet today.", style = MaterialTheme.typography.bodyMedium)
        } else {
            topApps.forEach { usage ->
                AppUsageRow(
                    label = usageStatsRepository.appLabel(usage.packageName),
                    durationMs = usage.durationMs
                )
            }
        }
    }
}

@Composable
private fun StatTile(label: String, value: String) {
    Card {
        Column(
            modifier = Modifier.padding(16.dp).size(width = 140.dp, height = 80.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(value, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(label, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun AppUsageRow(label: String, durationMs: Long) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge)
        Text(DateUtil.formatDuration(durationMs), style = MaterialTheme.typography.bodyLarge)
    }
}
