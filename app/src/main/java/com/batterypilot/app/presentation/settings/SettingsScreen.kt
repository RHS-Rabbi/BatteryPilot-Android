package com.batterypilot.app.presentation.settings

import android.Manifest
import android.content.Intent
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.core.content.FileProvider
import androidx.core.os.LocaleListCompat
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
import com.batterypilot.app.presentation.components.PageHeader
import com.batterypilot.app.presentation.components.SettingRow
import com.batterypilot.app.presentation.theme.BatteryPilotTheme
import com.batterypilot.app.presentation.theme.BpDimens
import com.batterypilot.app.service.monitoring.BatteryMonitorForegroundService
import com.batterypilot.app.util.formatter.BatteryFormatters
import kotlinx.coroutines.launch
import java.io.File

@Composable
fun SettingsScreen(
    container: AppContainer,
    onNavigateToAlerts: () -> Unit = {},
    onOpenOnboarding: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs by container.preferencesRepository.preferences
        .collectAsStateWithLifecycle(initialValue = UserPreferences())
    val mobileInfo = remember { container.deviceInfoReader.read() }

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

    // Preserved blink fix: user-tap only + language-tag comparison.
    val cycleLanguage: () -> Unit = {
        val next = if (prefs.language == AppLanguage.ENGLISH) AppLanguage.BENGALI else AppLanguage.ENGLISH
        scope.launch {
            container.preferencesRepository.setLanguage(next)
            val target = LocaleListCompat.forLanguageTags(next.tag)
            val currentTags = AppCompatDelegate.getApplicationLocales().toLanguageTags()
            if (currentTags != target.toLanguageTags()) {
                AppCompatDelegate.setApplicationLocales(target)
            }
        }
    }

    val cycleTheme: () -> Unit = {
        val order = ThemeMode.entries
        val next = order[(order.indexOf(prefs.themeMode) + 1) % order.size]
        scope.launch { container.preferencesRepository.setThemeMode(next) }
    }

    val toggleTempUnit: () -> Unit = {
        val next = if (prefs.temperatureUnit == TemperatureUnit.CELSIUS) TemperatureUnit.FAHRENHEIT else TemperatureUnit.CELSIUS
        scope.launch { container.preferencesRepository.setTemperatureUnit(next) }
    }

    val cycleCurrentUnit: () -> Unit = {
        val order = CurrentUnitMode.entries
        val next = order[(order.indexOf(prefs.currentUnitMode) + 1) % order.size]
        scope.launch { container.preferencesRepository.setCurrentUnitMode(next) }
    }

    val cyclePolarity: () -> Unit = {
        val order = CurrentPolarityMode.entries
        val next = order[(order.indexOf(prefs.currentPolarityMode) + 1) % order.size]
        scope.launch { container.preferencesRepository.setCurrentPolarityMode(next) }
    }

    SettingsContent(
        prefs = prefs,
        deviceSummary = "${mobileInfo.brand} ${mobileInfo.model}",
        onCycleTheme = cycleTheme,
        onCycleLanguage = cycleLanguage,
        onToggleTempUnit = toggleTempUnit,
        onToggleBackgroundService = {
            val enable = !prefs.backgroundServiceEnabled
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
        },
        onToggleAnimations = {
            scope.launch { container.preferencesRepository.setAnimationsEnabled(!prefs.animationsEnabled) }
        },
        onNavigateToAlerts = onNavigateToAlerts,
        onCycleCurrentUnit = cycleCurrentUnit,
        onCyclePolarity = cyclePolarity,
        onOpenOnboarding = onOpenOnboarding,
        onExportData = {
            scope.launch {
                container.reportRepository.exportPdfReport()
                    .onSuccess { shareFile(it, "application/pdf") }
                    .onFailure { Toast.makeText(context, "Export failed", Toast.LENGTH_SHORT).show() }
            }
        },
        onExportCsv = {
            scope.launch {
                container.reportRepository.exportCsvReport()
                    .onSuccess { shareFile(it, "text/csv") }
                    .onFailure { Toast.makeText(context, "CSV export failed", Toast.LENGTH_SHORT).show() }
            }
        },
        onBackupJson = {
            scope.launch {
                container.reportRepository.exportJsonBackup()
                    .onSuccess { shareFile(it, "application/json") }
                    .onFailure { Toast.makeText(context, "Backup failed", Toast.LENGTH_SHORT).show() }
            }
        },
        onRestoreJson = { restoreLauncher.launch(arrayOf("application/json", "*/*")) },
        onShowPrivacy = {
            infoDialogTitle = "Privacy policy"
            infoDialogBody = "BatteryPilot is 100% offline-first. It declares NO INTERNET permission, contains no ads, no analytics, no Firebase, and no account login. All battery logs stay strictly on your device."
        },
        onRequestReset = { showResetDialog = true }
    )

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            title = { Text("Reset local data?") },
            text = { Text("This deletes all saved snapshots, sessions, tests, and resets preferences.") },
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
internal fun SettingsContent(
    prefs: UserPreferences,
    deviceSummary: String,
    onCycleTheme: () -> Unit,
    onCycleLanguage: () -> Unit,
    onToggleTempUnit: () -> Unit,
    onToggleBackgroundService: () -> Unit,
    onToggleAnimations: () -> Unit,
    onNavigateToAlerts: () -> Unit,
    onCycleCurrentUnit: () -> Unit,
    onCyclePolarity: () -> Unit,
    onOpenOnboarding: () -> Unit,
    onExportData: () -> Unit,
    onExportCsv: () -> Unit,
    onBackupJson: () -> Unit,
    onRestoreJson: () -> Unit,
    onShowPrivacy: () -> Unit,
    onRequestReset: () -> Unit
) {
    val themeLabel = when (prefs.themeMode) {
        ThemeMode.AMOLED -> "AMOLED black"
        ThemeMode.DARK -> "Dark"
        ThemeMode.LIGHT -> "Light"
        ThemeMode.SYSTEM -> "System"
    }
    val designCapLabel = if (prefs.manualDesignCapacityMah > 0) "${prefs.manualDesignCapacityMah} mAh" else "Auto"
    val tempAlertLabel = BatteryFormatters.formatTemperature(prefs.highTempAlertC, prefs.temperatureUnit)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(
                horizontal = BpDimens.ScreenHorizontalPadding,
                vertical = BpDimens.ScreenVerticalPadding
            ),
        verticalArrangement = Arrangement.spacedBy(BpDimens.SectionSpacing)
    ) {
        PageHeader(
            title = "Settings",
            subtitle = "Offline · no tracking"
        )

        // Card 1 — exact match to Settings_04431dc2.png
        CleanSectionCard {
            SettingRow(title = "Theme", valueText = themeLabel, onClick = onCycleTheme)
            SettingRow(title = "Language", valueText = "English / বাংলা", onClick = onCycleLanguage)
            SettingRow(
                title = "Temperature unit",
                valueText = if (prefs.temperatureUnit == TemperatureUnit.CELSIUS) "°C" else "°F",
                onClick = onToggleTempUnit
            )
            SettingRow(title = "Design capacity", valueText = designCapLabel)
        }

        // Card 2 — exact match to Settings_04431dc2.png
        CleanSectionCard {
            SettingRow(title = "Charge alarm", valueText = "${prefs.chargeLimitAlarmPercent}%", onClick = onNavigateToAlerts)
            SettingRow(title = "Temperature alert", valueText = tempAlertLabel, onClick = onNavigateToAlerts)
            SettingRow(
                title = "Background monitoring",
                valueText = if (prefs.backgroundServiceEnabled) "On" else "Off",
                onClick = onToggleBackgroundService
            )
            SettingRow(
                title = "Animations",
                valueText = if (prefs.animationsEnabled) "On" else "Off",
                onClick = onToggleAnimations
            )
        }

        // Card 3 — exact match to Settings_04431dc2.png
        CleanSectionCard {
            SettingRow(title = "Export data", valueText = "PDF, CSV", onClick = onExportData)
            SettingRow(title = "Backup and restore", valueText = "Local", onClick = onBackupJson)
            SettingRow(title = "Privacy policy", onClick = onShowPrivacy)
        }

        // Below-fold advanced offline controls
        CleanSectionCard(title = "Advanced") {
            SettingRow(title = "Current unit", valueText = prefs.currentUnitMode.name.lowercase(), onClick = onCycleCurrentUnit)
            SettingRow(title = "Current polarity", valueText = prefs.currentPolarityMode.name.lowercase().replace("_", " "), onClick = onCyclePolarity)
            SettingRow(title = "Export CSV", valueText = "Share", onClick = onExportCsv)
            SettingRow(title = "Restore backup", valueText = "JSON", onClick = onRestoreJson)
            SettingRow(title = "OEM battery guide", valueText = "Open", onClick = onOpenOnboarding)
            SettingRow(title = stringResource(R.string.section_mobile_info), valueText = deviceSummary)
            SettingRow(title = "Reset local data", valueText = "Clear", onClick = onRequestReset)
        }
    }
}

private fun previewPrefs() = UserPreferences(
    themeMode = ThemeMode.AMOLED,
    manualDesignCapacityMah = 4000,
    highTempAlertC = 42f,
    chargeLimitAlarmPercent = 80,
    backgroundServiceEnabled = true,
    animationsEnabled = true
)

@Preview(showBackground = true, name = "Settings — Dark")
@Composable
private fun SettingsDarkPreview() {
    BatteryPilotTheme(darkTheme = true) {
        SettingsContent(previewPrefs(), "Sample Device", {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {})
    }
}

@Preview(showBackground = true, name = "Settings — Light")
@Composable
private fun SettingsLightPreview() {
    BatteryPilotTheme(darkTheme = false) {
        SettingsContent(previewPrefs().copy(themeMode = ThemeMode.LIGHT), "Sample Device", {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {})
    }
}

@Preview(showBackground = true, locale = "bn", name = "Settings — Bengali")
@Composable
private fun SettingsBengaliPreview() {
    BatteryPilotTheme(darkTheme = true, useBengaliTypography = true) {
        SettingsContent(previewPrefs().copy(language = AppLanguage.BENGALI), "Sample Device", {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {})
    }
}
