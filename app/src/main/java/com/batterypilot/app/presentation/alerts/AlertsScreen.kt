package com.batterypilot.app.presentation.alerts

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.batterypilot.app.di.AppContainer
import com.batterypilot.app.domain.model.UserPreferences
import com.batterypilot.app.presentation.components.CleanSectionCard
import com.batterypilot.app.presentation.components.PrimaryPillButton
import com.batterypilot.app.presentation.components.SecondaryTopBar
import com.batterypilot.app.presentation.components.SettingRow
import com.batterypilot.app.presentation.theme.BatteryPilotTheme
import com.batterypilot.app.presentation.theme.BpDimens
import com.batterypilot.app.util.formatter.BatteryFormatters
import kotlinx.coroutines.launch

@Composable
fun AlertsScreen(
    container: AppContainer,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs by container.preferencesRepository.preferences
        .collectAsStateWithLifecycle(initialValue = UserPreferences())

    var slowChargingEnabled by remember { mutableStateOf(true) }

    AlertsContent(
        prefs = prefs,
        slowChargingEnabled = slowChargingEnabled,
        onCycleChargeAlarm = {
            val targets = listOf(70, 75, 80, 85, 90, 95, 100)
            val next = targets[(targets.indexOf(prefs.chargeLimitAlarmPercent) + 1) % targets.size]
            scope.launch { container.preferencesRepository.setChargeLimitAlarmPercent(next) }
        },
        onToggleRepeat = { scope.launch { container.preferencesRepository.setRepeatingLimitAlarmEnabled(!prefs.repeatingLimitAlarmEnabled) } },
        onToggleSlowCharging = { slowChargingEnabled = !slowChargingEnabled },
        onCycleLowBattery = {
            val levels = listOf(10, 15, 20, 25, 30)
            val next = levels[(levels.indexOf(prefs.lowBatteryAlertPercent) + 1) % levels.size]
            scope.launch { container.preferencesRepository.setLowBatteryAlertPercent(next) }
        },
        onCycleHighTemp = {
            val temps = listOf(38f, 40f, 42f, 45f)
            val next = temps[(temps.indexOf(prefs.highTempAlertC) + 1) % temps.size]
            scope.launch { container.preferencesRepository.setHighTempAlertC(next) }
        },
        onToggleHighIdleDrain = { scope.launch { container.preferencesRepository.setUnusualDrainAlertEnabled(!prefs.unusualDrainAlertEnabled) } },
        onToggleOvernightReminder = { scope.launch { container.preferencesRepository.setOvernightReminderEnabled(!prefs.overnightReminderEnabled) } },
        onSave = {
            Toast.makeText(context, "Alerts saved", Toast.LENGTH_SHORT).show()
            onBack()
        },
        onBack = onBack
    )
}

@Composable
internal fun AlertsContent(
    prefs: UserPreferences,
    slowChargingEnabled: Boolean,
    onCycleChargeAlarm: () -> Unit,
    onToggleRepeat: () -> Unit,
    onToggleSlowCharging: () -> Unit,
    onCycleLowBattery: () -> Unit,
    onCycleHighTemp: () -> Unit,
    onToggleHighIdleDrain: () -> Unit,
    onToggleOvernightReminder: () -> Unit,
    onSave: () -> Unit,
    onBack: () -> Unit
) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = BpDimens.ScreenHorizontalPadding, vertical = 14.dp)
            ) {
                PrimaryPillButton(text = "Save alerts", onClick = onSave)
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(
                    horizontal = BpDimens.ScreenHorizontalPadding,
                    vertical = BpDimens.ScreenVerticalPadding
                ),
            verticalArrangement = Arrangement.spacedBy(BpDimens.SectionSpacing)
        ) {
            SecondaryTopBar(
                title = "Alerts",
                subtitle = "Choose when to be notified",
                onBack = onBack
            )

            // Card 1: Charging — exact match to Alerts_24c1feca.png
            CleanSectionCard(title = "Charging") {
                SettingRow("Charge alarm", valueText = "${prefs.chargeLimitAlarmPercent}%", onClick = onCycleChargeAlarm)
                SettingRow("Repeat until unplugged", valueText = if (prefs.repeatingLimitAlarmEnabled) "On" else "Off", onClick = onToggleRepeat)
                SettingRow("Slow charging", valueText = if (slowChargingEnabled) "On" else "Off", onClick = onToggleSlowCharging)
            }

            // Card 2: Battery — exact match to Alerts_24c1feca.png
            CleanSectionCard(title = "Battery") {
                SettingRow("Low battery", valueText = "${prefs.lowBatteryAlertPercent}%", onClick = onCycleLowBattery)
                SettingRow("High temperature", valueText = BatteryFormatters.formatTemperature(prefs.highTempAlertC, prefs.temperatureUnit), onClick = onCycleHighTemp)
                SettingRow("High idle drain", valueText = if (prefs.unusualDrainAlertEnabled) "On" else "Off", onClick = onToggleHighIdleDrain)
                SettingRow("Overnight reminder", valueText = if (prefs.overnightReminderEnabled) "On" else "Off", onClick = onToggleOvernightReminder)
            }
        }
    }
}

@Preview(showBackground = true, name = "Alerts — Dark")
@Composable
private fun AlertsDarkPreview() { BatteryPilotTheme(darkTheme = true) { AlertsContent(UserPreferences(repeatingLimitAlarmEnabled = true, overnightReminderEnabled = false), true, {}, {}, {}, {}, {}, {}, {}, {}, {}) } }

@Preview(showBackground = true, name = "Alerts — Light")
@Composable
private fun AlertsLightPreview() { BatteryPilotTheme(darkTheme = false) { AlertsContent(UserPreferences(repeatingLimitAlarmEnabled = true, overnightReminderEnabled = false), true, {}, {}, {}, {}, {}, {}, {}, {}, {}) } }

@Preview(showBackground = true, locale = "bn", name = "Alerts — Bengali")
@Composable
private fun AlertsBengaliPreview() { BatteryPilotTheme(darkTheme = true, useBengaliTypography = true) { AlertsContent(UserPreferences(repeatingLimitAlarmEnabled = true, overnightReminderEnabled = false), true, {}, {}, {}, {}, {}, {}, {}, {}, {}) } }
