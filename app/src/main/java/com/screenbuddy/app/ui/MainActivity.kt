package com.screenbuddy.app.ui

import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.lifecycleScope
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.screenbuddy.app.ScreenbuddyApp
import com.screenbuddy.app.data.ExportFormat
import com.screenbuddy.app.data.ExportManager
import com.screenbuddy.app.data.SettingsRepository
import com.screenbuddy.app.tracking.OverlayPermission
import com.screenbuddy.app.tracking.UsageStatsRepository
import com.screenbuddy.app.ui.theme.ScreenbuddyTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val notificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    private var pendingExportFormat: ExportFormat? = null

    private val exportDocumentLauncher =
        registerForActivityResult(ActivityResultContracts.CreateDocument("*/*")) { uri ->
            val format = pendingExportFormat
            pendingExportFormat = null
            if (uri != null && format != null) {
                val app = application as ScreenbuddyApp
                lifecycleScope.launch {
                    ExportManager(applicationContext).export(app.database, uri, format)
                }
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            notificationPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        }

        val app = application as ScreenbuddyApp
        val usageStatsRepository = UsageStatsRepository(applicationContext)
        val settingsRepository = SettingsRepository(applicationContext)

        setContent {
            ScreenbuddyTheme {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    var hasUsageAccess by remember { mutableStateOf(usageStatsRepository.hasUsageAccess()) }
                    var hasOverlayPermission by remember { mutableStateOf(OverlayPermission.isGranted(applicationContext)) }
                    val lifecycleOwner = LocalLifecycleOwner.current
                    androidx.compose.runtime.DisposableEffect(lifecycleOwner) {
                        val observer = LifecycleEventObserver { _, event ->
                            if (event == Lifecycle.Event.ON_RESUME) {
                                hasUsageAccess = usageStatsRepository.hasUsageAccess()
                                hasOverlayPermission = OverlayPermission.isGranted(applicationContext)
                            }
                        }
                        lifecycleOwner.lifecycle.addObserver(observer)
                        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
                    }

                    val navController = rememberNavController()
                    NavHost(navController = navController, startDestination = "dashboard") {
                        composable("dashboard") {
                            DashboardScreen(
                                database = app.database,
                                usageStatsRepository = usageStatsRepository,
                                settingsRepository = settingsRepository,
                                hasUsageAccess = hasUsageAccess,
                                onRequestUsageAccess = { openUsageAccessSettings() },
                                onOpenSettings = { navController.navigate("settings") }
                            )
                        }
                        composable("settings") {
                            SettingsScreen(
                                settingsRepository = settingsRepository,
                                onBack = { navController.popBackStack() },
                                onExport = { format -> startExport(format) },
                                hasOverlayPermission = hasOverlayPermission,
                                onRequestOverlayPermission = { startActivity(OverlayPermission.requestIntent(this@MainActivity)) }
                            )
                        }
                    }
                }
            }
        }
    }

    private fun openUsageAccessSettings() {
        startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
    }

    private fun startExport(format: ExportFormat) {
        pendingExportFormat = format
        val extension = if (format == ExportFormat.CSV) "csv" else "json"
        val fileName = "screenbuddy_export_${com.screenbuddy.app.util.DateUtil.today()}.$extension"
        exportDocumentLauncher.launch(fileName)
    }
}
