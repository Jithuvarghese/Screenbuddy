package com.screenbuddy.app.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.screenbuddy.app.data.SettingsRepository
import com.screenbuddy.app.util.DateUtil
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    settingsRepository: SettingsRepository,
    onBack: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val budgetMs by settingsRepository.dailyBudgetMs.collectAsState(initial = SettingsRepository.DEFAULT_BUDGET_MS)
    val cadenceSeconds by settingsRepository.updateCadenceSeconds.collectAsState(initial = SettingsRepository.DEFAULT_CADENCE_SECONDS)

    var budgetHours by remember(budgetMs) { mutableFloatStateOf(budgetMs / 3_600_000f) }

    Column(modifier = Modifier.fillMaxWidth().padding(24.dp)) {
        Row(modifier = Modifier.fillMaxWidth()) {
            TextButton(onClick = onBack) { Text("< Back") }
        }

        Text("Daily budget", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text(DateUtil.formatDuration((budgetHours * 3_600_000).toLong()), style = MaterialTheme.typography.bodyLarge)
        Slider(
            value = budgetHours,
            onValueChange = { budgetHours = it },
            valueRange = 0.5f..12f,
            steps = 22,
            onValueChangeFinished = {
                scope.launch { settingsRepository.setDailyBudgetMs((budgetHours * 3_600_000).toLong()) }
            }
        )

        Spacer(modifier = Modifier.height(24.dp))

        Text("Update cadence", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text("How often the live notification refreshes.", style = MaterialTheme.typography.bodySmall)
        Spacer(modifier = Modifier.height(8.dp))
        Row {
            listOf(30, 60).forEach { seconds ->
                FilterChip(
                    selected = cadenceSeconds == seconds,
                    onClick = { scope.launch { settingsRepository.setUpdateCadenceSeconds(seconds) } },
                    label = { Text("${seconds}s") },
                    modifier = Modifier.padding(end = 8.dp)
                )
            }
        }
    }
}
