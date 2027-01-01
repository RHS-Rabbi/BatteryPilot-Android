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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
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
import androidx.compose.ui.unit.dp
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
import com.batterypilot.app.presentation.components.PrimaryPillButton
import com.batterypilot.app.presentation.components.SecondaryPillButton
import com.batterypilot.app.presentation.components.SettingRow
import com.batterypilot.app.presentation.theme.BatteryPilotTheme
import com.batterypilot.app.presentation.theme.BpDimens
import com.batterypilot.app.service.monitoring.BatteryMonitorForegroundService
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

    // Preserved blink fix: update DataStore and only call AppCompatDelegate.setApplicationLocales
    // from user tap, guarded by language-tag comparison.
    val applyLanguage: (AppLanguage) -> Unit = { selected ->
        scope.launch {
            container.preferencesRepository.setLanguage(selected)
            val target = LocaleListCompat.forLanguageTags(selected.tag)
            val currentTags = AppCompatDelegate.getApplicationLocales().toLanguageTags()
            if (currentTags != target.toLanguageTags()) {
                AppCompatDelegate.setApplicationLocales(target)
            }
        }
    }

    SettingsContent(
        prefs = prefs,
        deviceSummary = "${mobileInfo.brand} ${mobileInfo.model} · Android ${mobileInfo.androidVersion} (${mobileInfo.apiLevel})",
        onSelectTheme = { mode -> scope.launch { container.preferencesRepository.setThemeMode(mode) } },
        onSelectLanguage = applyLanguage,
        onSelectTemperatureUnit = { unit -> scope.launch { container.preferencesRepository.setTemperatureUnit(unit) } },
        onToggleAnimations = { enabled -> scope.launch { container.preferencesRepository.setAnimationsEnabled(enabled) } },
        onToggleBackgroundService = { enable ->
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
        onToggleNotifications = { enabled -> scope.launch { container.preferencesRepository.setNotificationsEnabled(enabled) } },
        onToggleRepeatingAlarm = { enabled -> scope.launch { container.preferencesRepository.setRepeatingLimitAlarmEnabled(enabled) } },
        onToggleOvernightReminder = { enabled -> scope.launch { container.preferencesRepository.setOvernightReminderEnabled(enabled) } },
        onToggleUnusualDrain = { enabled -> scope.launch { container.preferencesRepository.setUnusualDrainAlertEnabled(enabled) } },
        onSelectCurrentUnit = { mode -> scope.launch { container.preferencesRepository.setCurrentUnitMode(mode) } },
        onSelectCurrentPolarity = { mode -> scope.launch { container.preferencesRepository.setCurrentPolarityMode(mode) } },
        onNavigateToAlerts = onNavigateToAlerts,
        onOpenOnboarding = onOpenOnboarding,
        onExportPdf = {
            scope.launch {
                container.reportRepository.exportPdfReport()
                    .onSuccess { shareFile(it, "application/pdf") }
                    .onFailure { Toast.makeText(context, "PDF export failed", Toast.LENGTH_SHORT).show() }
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
            infoDialogTitle = "Privacy Policy"
            infoDialogBody = "BatteryPilot is 100% offline-first. It declares NO INTERNET permission, contains no ads, no analytics, no Firebase, and no account login. All battery logs stay strictly in local Room storage on your device."
        },
        onShowLicense = {
            infoDialogTitle = "Open Source License (MIT)"
            infoDialogBody = "BatteryPilot is released under the MIT License. Uses AndroidX Jetpack Compose, Material 3, Room, DataStore, WorkManager, Navigation Compose, and Kotlin Coroutines (Apache 2.0)."
        },
        onRequestReset = { showResetDialog = true }
    )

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

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SettingsContent(
    prefs: UserPreferences,
    deviceSummary: String,
    onSelectTheme: (ThemeMode) -> Unit,
    onSelectLanguage: (AppLanguage) -> Unit,
    onSelectTemperatureUnit: (TemperatureUnit) -> Unit,
    onToggleAnimations: (Boolean) -> Unit,
    onToggleBackgroundService: (Boolean) -> Unit,
    onToggleNotifications: (Boolean) -> Unit,
    onToggleRepeatingAlarm: (Boolean) -> Unit,
    onToggleOvernightReminder: (Boolean) -> Unit,
    onToggleUnusualDrain: (Boolean) -> Unit,
    onSelectCurrentUnit: (CurrentUnitMode) -> Unit,
    onSelectCurrentPolarity: (CurrentPolarityMode) -> Unit,
    onNavigateToAlerts: () -> Unit,
    onOpenOnboarding: () -> Unit,
    onExportPdf: () -> Unit,
    onExportCsv: () -> Unit,
    onBackupJson: () -> Unit,
    onRestoreJson: () -> Unit,
    onShowPrivacy: () -> Unit,
    onShowLicense: () -> Unit,
    onRequestReset: () -> Unit
) {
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
            title = stringResource(R.string.settings_title),
            subtitle = "Offline-first preferences"
        )

        // Group 1: Appearance & Language
        CleanSectionCard(title = "Appearance & Language") {
            Text("Theme", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ThemeMode.entries.forEach { mode ->
                    val label = if (mode == ThemeMode.AMOLED) "AMOLED" else mode.name.lowercase().replaceFirstChar { it.uppercase() }
                    FilterChip(
                        selected = prefs.themeMode == mode,
                        onClick = { onSelectTheme(mode) },
                        label = { Text(label) },
                        modifier = Modifier.heightIn(min = BpDimens.MinTouchTarget)
                    )
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text("Language", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = prefs.language == AppLanguage.ENGLISH,
                    onClick = { onSelectLanguage(AppLanguage.ENGLISH) },
                    label = { Text("English") },
                    modifier = Modifier.heightIn(min = BpDimens.MinTouchTarget)
                )
                FilterChip(
                    selected = prefs.language == AppLanguage.BENGALI,
                    onClick = { onSelectLanguage(AppLanguage.BENGALI) },
                    label = { Text("বাংলা (Bengali)") },
                    modifier = Modifier.heightIn(min = BpDimens.MinTouchTarget)
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text("Temperature Unit", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = prefs.temperatureUnit == TemperatureUnit.CELSIUS,
                    onClick = { onSelectTemperatureUnit(TemperatureUnit.CELSIUS) },
                    label = { Text("Celsius (°C)") },
                    modifier = Modifier.heightIn(min = BpDimens.MinTouchTarget)
                )
                FilterChip(
                    selected = prefs.temperatureUnit == TemperatureUnit.FAHRENHEIT,
                    onClick = { onSelectTemperatureUnit(TemperatureUnit.FAHRENHEIT) },
                    label = { Text("Fahrenheit (°F)") },
                    modifier = Modifier.heightIn(min = BpDimens.MinTouchTarget)
                )
            }
            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outline)
            SettingRow(
                title = "Enable animations",
                subtitle = "Also respects system Remove Animations setting",
                trailing = { Switch(checked = prefs.animationsEnabled, onCheckedChange = onToggleAnimations) }
            )
        }

        // Group 2: Alerts & Monitoring
        CleanSectionCard(title = "Alerts & Monitoring") {
            SettingRow(
                title = stringResource(R.string.action_open_alerts),
                subtitle = "Charge targets, low battery & temperature limits",
                onClick = onNavigateToAlerts
            )
            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp), color = MaterialTheme.colorScheme.outline)
            SettingRow(
                title = "Live foreground monitoring service",
                subtitle = "Event-driven, zero wake locks, quiet notification (mA, W, °C)",
                trailing = { Switch(checked = prefs.backgroundServiceEnabled, onCheckedChange = onToggleBackgroundService) }
            )
            Text(
                text = "On Android 8+, charging alerts and screen-on/off tracking may be unreliable when this service is off.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 6.dp)
            )
            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp), color = MaterialTheme.colorScheme.outline)
            SettingRow(
                title = "Notifications enabled",
                trailing = { Switch(checked = prefs.notificationsEnabled, onCheckedChange = onToggleNotifications) }
            )
            SettingRow(
                title = "Repeating charge-limit alarm",
                trailing = { Switch(checked = prefs.repeatingLimitAlarmEnabled, onCheckedChange = onToggleRepeatingAlarm) }
            )
            SettingRow(
                title = "Overnight charging reminder",
                trailing = { Switch(checked = prefs.overnightReminderEnabled, onCheckedChange = onToggleOvernightReminder) }
            )
            SettingRow(
                title = "Unusual drain alert",
                trailing = { Switch(checked = prefs.unusualDrainAlertEnabled, onCheckedChange = onToggleUnusualDrain) }
            )
            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outline)
            Text("Current unit override", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = prefs.currentUnitMode == CurrentUnitMode.AUTO, onClick = { onSelectCurrentUnit(CurrentUnitMode.AUTO) }, label = { Text("Auto") }, modifier = Modifier.heightIn(min = BpDimens.MinTouchTarget))
                FilterChip(selected = prefs.currentUnitMode == CurrentUnitMode.MICRO_AMPS, onClick = { onSelectCurrentUnit(CurrentUnitMode.MICRO_AMPS) }, label = { Text("µA") }, modifier = Modifier.heightIn(min = BpDimens.MinTouchTarget))
                FilterChip(selected = prefs.currentUnitMode == CurrentUnitMode.MILLI_AMPS, onClick = { onSelectCurrentUnit(CurrentUnitMode.MILLI_AMPS) }, label = { Text("mA") }, modifier = Modifier.heightIn(min = BpDimens.MinTouchTarget))
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text("Current sign polarity", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = prefs.currentPolarityMode == CurrentPolarityMode.AUTO, onClick = { onSelectCurrentPolarity(CurrentPolarityMode.AUTO) }, label = { Text("Auto") }, modifier = Modifier.heightIn(min = BpDimens.MinTouchTarget))
                FilterChip(selected = prefs.currentPolarityMode == CurrentPolarityMode.NORMAL_POSITIVE_CHARGE, onClick = { onSelectCurrentPolarity(CurrentPolarityMode.NORMAL_POSITIVE_CHARGE) }, label = { Text("Normal") }, modifier = Modifier.heightIn(min = BpDimens.MinTouchTarget))
                FilterChip(selected = prefs.currentPolarityMode == CurrentPolarityMode.INVERTED, onClick = { onSelectCurrentPolarity(CurrentPolarityMode.INVERTED) }, label = { Text("Inverted") }, modifier = Modifier.heightIn(min = BpDimens.MinTouchTarget))
            }
            Spacer(modifier = Modifier.height(10.dp))
            SecondaryPillButton(text = "Open OEM Battery Optimization Guide", onClick = onOpenOnboarding)
        }

        // Group 3: Data & Privacy
        CleanSectionCard(title = "Data & Privacy") {
            SettingRow(
                title = stringResource(R.string.section_mobile_info),
                subtitle = "$deviceSummary · Full details on Home"
            )
            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outline)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PrimaryPillButton(text = "Export PDF", onClick = onExportPdf, modifier = Modifier.weight(1f))
                SecondaryPillButton(text = "Export CSV", onClick = onExportCsv, modifier = Modifier.weight(1f))
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SecondaryPillButton(text = "Backup DB", onClick = onBackupJson, modifier = Modifier.weight(1f))
                SecondaryPillButton(text = "Restore DB", onClick = onRestoreJson, modifier = Modifier.weight(1f))
            }
            Spacer(modifier = Modifier.height(8.dp))
            SettingRow(
                title = "Privacy Policy",
                subtitle = "Zero INTERNET permission · 100% local Room storage",
                onClick = onShowPrivacy
            )
            SettingRow(
                title = "Open Source License (MIT)",
                subtitle = "Third-party libraries and license details",
                onClick = onShowLicense
            )
            Spacer(modifier = Modifier.height(4.dp))
            TextButton(
                onClick = onRequestReset,
                modifier = Modifier.fillMaxWidth().heightIn(min = BpDimens.MinTouchTarget)
            ) {
                Text("Reset Application Data", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

private fun previewSettingsPrefs() = UserPreferences(
    themeMode = ThemeMode.DARK,
    language = AppLanguage.ENGLISH,
    temperatureUnit = TemperatureUnit.CELSIUS,
    animationsEnabled = true,
    backgroundServiceEnabled = false,
    notificationsEnabled = true,
    repeatingLimitAlarmEnabled = true
)

@Preview(showBackground = true, name = "Settings — Dark")
@Composable
private fun SettingsDarkPreview() {
    BatteryPilotTheme(darkTheme = true) {
        SettingsContent(previewSettingsPrefs(), "Sample Device · Android 14 (API 34)", {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {})
    }
}

@Preview(showBackground = true, name = "Settings — Light")
@Composable
private fun SettingsLightPreview() {
    BatteryPilotTheme(darkTheme = false) {
        SettingsContent(previewSettingsPrefs().copy(themeMode = ThemeMode.LIGHT), "Sample Device · Android 14 (API 34)", {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {})
    }
}

@Preview(showBackground = true, locale = "bn", name = "Settings — Bengali")
@Composable
private fun SettingsBengaliPreview() {
    BatteryPilotTheme(darkTheme = true, useBengaliTypography = true) {
        SettingsContent(previewSettingsPrefs().copy(language = AppLanguage.BENGALI), "Sample Device · Android 14 (API 34)", {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {})
    }
}
