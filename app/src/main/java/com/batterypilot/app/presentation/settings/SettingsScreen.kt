package com.batterypilot.app.presentation.settings

import android.Manifest
import android.content.Intent
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.batterypilot.app.R
import com.batterypilot.app.di.AppContainer
import com.batterypilot.app.domain.model.AppLanguage
import com.batterypilot.app.domain.model.CurrentPolarityMode
import com.batterypilot.app.domain.model.CurrentUnitMode
import com.batterypilot.app.domain.model.TemperatureUnit
import com.batterypilot.app.domain.model.ThemeMode
import com.batterypilot.app.domain.model.UserPreferences
import com.batterypilot.app.presentation.components.CleanSectionCard
import com.batterypilot.app.service.monitoring.BatteryMonitorForegroundService
import kotlinx.coroutines.launch
import java.io.File

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    container: AppContainer,
    onOpenOnboarding: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs by container.preferencesRepository.preferences
        .collectAsStateWithLifecycle(initialValue = UserPreferences())

    var showResetDialog by remember { mutableStateOf(false) }
    var infoDialogTitle by remember { mutableStateOf<String?>(null) }
    var infoDialogBody by remember { mutableStateOf("") }

    val notifPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            scope.launch {
                container.preferencesRepository.setBackgroundServiceEnabled(true)
                BatteryMonitorForegroundService.start(context)
            }
        }
    }

    val restoreLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val json = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                if (json != null) {
                    val result = container.reportRepository.restoreJsonBackup(json)
                    val msg = result.fold(
                        onSuccess = { "Restored $it snapshot(s)." },
                        onFailure = { "Restore failed: ${it.message}" }
                    )
                    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    fun shareFile(file: File, mimeType: String) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(shareIntent, "Share BatteryPilot File"))
    }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(stringResource(R.string.settings_title), style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onBackground)

        // Theme (including AMOLED Black), Language & Animations
        CleanSectionCard(title = "Appearance, Language & Animations") {
            Text("Theme", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ThemeMode.entries.forEach { mode ->
                    val label = if (mode == ThemeMode.AMOLED) "AMOLED Black" else mode.name.lowercase().replaceFirstChar { it.uppercase() }
                    FilterChip(
                        selected = prefs.themeMode == mode,
                        onClick = { scope.launch { container.preferencesRepository.setThemeMode(mode) } },
                        label = { Text(label) }
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text("Language", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = prefs.language == AppLanguage.ENGLISH, onClick = { scope.launch { container.preferencesRepository.setLanguage(AppLanguage.ENGLISH) } }, label = { Text("English") })
                FilterChip(selected = prefs.language == AppLanguage.BENGALI, onClick = { scope.launch { container.preferencesRepository.setLanguage(AppLanguage.BENGALI) } }, label = { Text("বাংলা (Bengali)") })
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text("Temperature Unit", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = prefs.temperatureUnit == TemperatureUnit.CELSIUS, onClick = { scope.launch { container.preferencesRepository.setTemperatureUnit(TemperatureUnit.CELSIUS) } }, label = { Text("Celsius (°C)") })
                FilterChip(selected = prefs.temperatureUnit == TemperatureUnit.FAHRENHEIT, onClick = { scope.launch { container.preferencesRepository.setTemperatureUnit(TemperatureUnit.FAHRENHEIT) } }, label = { Text("Fahrenheit (°F)") })
            }
            Spacer(modifier = Modifier.height(6.dp))
            ToggleRow("Enable animations (also respects system setting)", prefs.animationsEnabled) {
                scope.launch { container.preferencesRepository.setAnimationsEnabled(it) }
            }
        }

        // Optional Background Foreground Service & Notifications
        CleanSectionCard(title = "Background Monitoring & Alerts") {
            ToggleRow("Live foreground monitoring service", prefs.backgroundServiceEnabled) { enable ->
                if (enable) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        !container.notificationHelper.canPostNotifications()
                    ) {
                        notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        scope.launch {
                            container.preferencesRepository.setBackgroundServiceEnabled(true)
                            BatteryMonitorForegroundService.start(context)
                        }
                    }
                } else {
                    scope.launch {
                        container.preferencesRepository.setBackgroundServiceEnabled(false)
                        BatteryMonitorForegroundService.stop(context)
                    }
                }
            }
            Text(
                text = "Event-driven with zero wake locks and a quiet live notification (mA, W, temperature). On Android 8+, charging alerts and screen-on/off tracking may be unreliable when this service is off.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 8.dp)
            )
            ToggleRow("Notifications enabled", prefs.notificationsEnabled) {
                scope.launch { container.preferencesRepository.setNotificationsEnabled(it) }
            }
            ToggleRow("Repeating charge-limit alarm", prefs.repeatingLimitAlarmEnabled) {
                scope.launch { container.preferencesRepository.setRepeatingLimitAlarmEnabled(it) }
            }
            ToggleRow("Overnight charging reminder", prefs.overnightReminderEnabled) {
                scope.launch { container.preferencesRepository.setOvernightReminderEnabled(it) }
            }
            ToggleRow("Unusual drain alert", prefs.unusualDrainAlertEnabled) {
                scope.launch { container.preferencesRepository.setUnusualDrainAlertEnabled(it) }
            }
            Spacer(modifier = Modifier.height(6.dp))
            OutlinedButton(onClick = onOpenOnboarding, modifier = Modifier.fillMaxWidth()) {
                Text("Open OEM Battery Optimization Guide")
            }
        }

        // Manual Current Calibration (for unusual OEM kernels)
        CleanSectionCard(title = "Current Sensor Calibration") {
            Text("Unit override", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = prefs.currentUnitMode == CurrentUnitMode.AUTO, onClick = { scope.launch { container.preferencesRepository.setCurrentUnitMode(CurrentUnitMode.AUTO) } }, label = { Text("Auto") })
                FilterChip(selected = prefs.currentUnitMode == CurrentUnitMode.MICRO_AMPS, onClick = { scope.launch { container.preferencesRepository.setCurrentUnitMode(CurrentUnitMode.MICRO_AMPS) } }, label = { Text("µA") })
                FilterChip(selected = prefs.currentUnitMode == CurrentUnitMode.MILLI_AMPS, onClick = { scope.launch { container.preferencesRepository.setCurrentUnitMode(CurrentUnitMode.MILLI_AMPS) } }, label = { Text("mA") })
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text("Sign polarity", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = prefs.currentPolarityMode == CurrentPolarityMode.AUTO, onClick = { scope.launch { container.preferencesRepository.setCurrentPolarityMode(CurrentPolarityMode.AUTO) } }, label = { Text("Auto") })
                FilterChip(selected = prefs.currentPolarityMode == CurrentPolarityMode.NORMAL_POSITIVE_CHARGE, onClick = { scope.launch { container.preferencesRepository.setCurrentPolarityMode(CurrentPolarityMode.NORMAL_POSITIVE_CHARGE) } }, label = { Text("Normal") })
                FilterChip(selected = prefs.currentPolarityMode == CurrentPolarityMode.INVERTED, onClick = { scope.launch { container.preferencesRepository.setCurrentPolarityMode(CurrentPolarityMode.INVERTED) } }, label = { Text("Inverted") })
            }
        }

        CleanSectionCard(title = "Reports & Local Backup") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = {
                    scope.launch {
                        container.reportRepository.exportPdfReport()
                            .onSuccess { shareFile(it, "application/pdf") }
                            .onFailure { Toast.makeText(context, "PDF export failed", Toast.LENGTH_SHORT).show() }
                    }
                }, modifier = Modifier.weight(1f)) { Text("Export PDF") }
                OutlinedButton(onClick = {
                    scope.launch {
                        container.reportRepository.exportCsvReport()
                            .onSuccess { shareFile(it, "text/csv") }
                            .onFailure { Toast.makeText(context, "CSV export failed", Toast.LENGTH_SHORT).show() }
                    }
                }, modifier = Modifier.weight(1f)) { Text("Export CSV") }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = {
                    scope.launch {
                        container.reportRepository.exportJsonBackup()
                            .onSuccess { shareFile(it, "application/json") }
                            .onFailure { Toast.makeText(context, "Backup failed", Toast.LENGTH_SHORT).show() }
                    }
                }, modifier = Modifier.weight(1f)) { Text("Backup DB") }
                OutlinedButton(onClick = { restoreLauncher.launch(arrayOf("application/json", "*/*")) }, modifier = Modifier.weight(1f)) { Text("Restore DB") }
            }
        }

        CleanSectionCard(title = "Privacy & About") {
            OutlinedButton(onClick = {
                infoDialogTitle = "Privacy Policy"
                infoDialogBody = "BatteryPilot is 100% offline-first. It declares NO INTERNET permission, contains no ads, no analytics, no Firebase, and no account login. All battery logs stay strictly in local Room storage on your device."
            }, modifier = Modifier.fillMaxWidth()) { Text("Privacy Policy") }
            Spacer(modifier = Modifier.height(6.dp))
            OutlinedButton(onClick = {
                infoDialogTitle = "Open Source License (MIT)"
                infoDialogBody = "BatteryPilot is released under the MIT License. Uses AndroidX Jetpack Compose, Material 3, Room, DataStore, WorkManager, Navigation Compose, and Kotlin Coroutines (Apache 2.0)."
            }, modifier = Modifier.fillMaxWidth()) { Text("License") }
            Spacer(modifier = Modifier.height(8.dp))
            TextButton(onClick = { showResetDialog = true }, modifier = Modifier.fillMaxWidth()) {
                Text("Reset Application Data", color = MaterialTheme.colorScheme.error)
            }
        }
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            title = { Text("Reset all local data?") },
            text = { Text("This deletes all saved snapshots, charging sessions, charger tests, overnight tests, and resets preferences.") },
            confirmButton = {
                TextButton(onClick = {
                    showResetDialog = false
                    scope.launch {
                        BatteryMonitorForegroundService.stop(context)
                        container.batteryRepository.clearAllData()
                        container.preferencesRepository.resetPreferences()
                    }
                }) { Text("Reset", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { showResetDialog = false }) { Text("Cancel") } }
        )
    }

    if (infoDialogTitle != null) {
        AlertDialog(
            onDismissRequest = { infoDialogTitle = null },
            title = { Text(infoDialogTitle!!) },
            text = { Text(infoDialogBody) },
            confirmButton = { TextButton(onClick = { infoDialogTitle = null }) { Text("Close") } }
        )
    }
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f).padding(end = 12.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
