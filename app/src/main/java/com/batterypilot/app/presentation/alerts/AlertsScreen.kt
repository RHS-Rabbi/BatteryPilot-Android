package com.batterypilot.app.presentation.alerts

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.batterypilot.app.R
import com.batterypilot.app.di.AppContainer
import com.batterypilot.app.domain.model.TemperatureUnit
import com.batterypilot.app.domain.model.UserPreferences
import com.batterypilot.app.presentation.components.CleanSectionCard
import com.batterypilot.app.presentation.components.SecondaryTopBar
import com.batterypilot.app.presentation.components.SettingRow
import com.batterypilot.app.presentation.theme.BatteryPilotTheme
import com.batterypilot.app.presentation.theme.BpDimens
import com.batterypilot.app.util.constants.BatteryConstants
import com.batterypilot.app.util.formatter.BatteryFormatters
import kotlinx.coroutines.launch

@Composable
fun AlertsScreen(
    container: AppContainer,
    onBack: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val prefs by container.preferencesRepository.preferences
        .collectAsStateWithLifecycle(initialValue = UserPreferences())

    AlertsContent(
        prefs = prefs,
        onToggleNotifications = { scope.launch { container.preferencesRepository.setNotificationsEnabled(it) } },
        onToggleRepeatingAlarm = { scope.launch { container.preferencesRepository.setRepeatingLimitAlarmEnabled(it) } },
        onSelectChargeLimit = { scope.launch { container.preferencesRepository.setChargeLimitAlarmPercent(it) } },
        onToggleChargingAlert = { scope.launch { container.preferencesRepository.toggleChargingAlert(it) } },
        onSelectLowBattery = { scope.launch { container.preferencesRepository.setLowBatteryAlertPercent(it) } },
        onSelectHighTemp = { scope.launch { container.preferencesRepository.setHighTempAlertC(it) } },
        onSelectChargingTemp = { scope.launch { container.preferencesRepository.setChargingTempWarningC(it) } },
        onToggleOvernightReminder = { scope.launch { container.preferencesRepository.setOvernightReminderEnabled(it) } },
        onToggleUnusualDrain = { scope.launch { container.preferencesRepository.setUnusualDrainAlertEnabled(it) } },
        onBack = onBack
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AlertsContent(
    prefs: UserPreferences,
    onToggleNotifications: (Boolean) -> Unit,
    onToggleRepeatingAlarm: (Boolean) -> Unit,
    onSelectChargeLimit: (Int) -> Unit,
    onToggleChargingAlert: (Int) -> Unit,
    onSelectLowBattery: (Int) -> Unit,
    onSelectHighTemp: (Float) -> Unit,
    onSelectChargingTemp: (Float) -> Unit,
    onToggleOvernightReminder: (Boolean) -> Unit,
    onToggleUnusualDrain: (Boolean) -> Unit,
    onBack: () -> Unit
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
        SecondaryTopBar(
            title = stringResource(R.string.alerts_title),
            subtitle = "Customize charging & safety warnings",
            onBack = onBack
        )

        CleanSectionCard(title = "General Alert Switches") {
            SettingRow(
                title = "Notifications enabled",
                subtitle = "Master switch for all BatteryPilot alerts",
                trailing = { Switch(checked = prefs.notificationsEnabled, onCheckedChange = onToggleNotifications) }
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            SettingRow(
                title = "Repeating charge-limit alarm",
                subtitle = "Repeats every 5 minutes until unplugged or dismissed",
                trailing = { Switch(checked = prefs.repeatingLimitAlarmEnabled, onCheckedChange = onToggleRepeatingAlarm) }
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            SettingRow(
                title = "Overnight charging reminder",
                trailing = { Switch(checked = prefs.overnightReminderEnabled, onCheckedChange = onToggleOvernightReminder) }
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            SettingRow(
                title = "Unusual drain alert",
                trailing = { Switch(checked = prefs.unusualDrainAlertEnabled, onCheckedChange = onToggleUnusualDrain) }
            )
        }

        CleanSectionCard(title = "Repeating Charge-Limit Target") {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(70, 75, 80, 85, 90, 95, 100).forEach { target ->
                    FilterChip(
                        selected = prefs.chargeLimitAlarmPercent == target,
                        onClick = { onSelectChargeLimit(target) },
                        label = { Text("$target%") },
                        modifier = Modifier.heightIn(min = BpDimens.MinTouchTarget)
                    )
                }
            }
        }

        CleanSectionCard(title = stringResource(R.string.section_charging_alerts)) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BatteryConstants.CHARGING_ALERT_TARGETS.forEach { target ->
                    FilterChip(
                        selected = prefs.enabledChargingAlerts.contains(target),
                        onClick = { onToggleChargingAlert(target) },
                        label = { Text("$target%") },
                        modifier = Modifier.heightIn(min = BpDimens.MinTouchTarget)
                    )
                }
            }
        }

        CleanSectionCard(title = "Safety Thresholds") {
            Text("Low Battery Alert", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(10, 15, 20, 25, 30).forEach { lvl ->
                    FilterChip(
                        selected = prefs.lowBatteryAlertPercent == lvl,
                        onClick = { onSelectLowBattery(lvl) },
                        label = { Text("$lvl%") },
                        modifier = Modifier.heightIn(min = BpDimens.MinTouchTarget)
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text("High Temperature Warning", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(38f, 40f, 42f, 45f).forEach { tempC ->
                    FilterChip(
                        selected = prefs.highTempAlertC == tempC,
                        onClick = { onSelectHighTemp(tempC) },
                        label = { Text(BatteryFormatters.formatTemperature(tempC, prefs.temperatureUnit)) },
                        modifier = Modifier.heightIn(min = BpDimens.MinTouchTarget)
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text("Charging Temperature Warning", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(40f, 42f, 44f, 46f).forEach { tempC ->
                    FilterChip(
                        selected = prefs.chargingTempWarningC == tempC,
                        onClick = { onSelectChargingTemp(tempC) },
                        label = { Text(BatteryFormatters.formatTemperature(tempC, prefs.temperatureUnit)) },
                        modifier = Modifier.heightIn(min = BpDimens.MinTouchTarget)
                    )
                }
            }
        }
    }
}

@Preview(showBackground = true, name = "Alerts — Dark")
@Composable
private fun AlertsDarkPreview() {
    BatteryPilotTheme(darkTheme = true) {
        AlertsContent(UserPreferences(repeatingLimitAlarmEnabled = true, temperatureUnit = TemperatureUnit.CELSIUS), {}, {}, {}, {}, {}, {}, {}, {}, {}, {})
    }
}

@Preview(showBackground = true, name = "Alerts — Light")
@Composable
private fun AlertsLightPreview() {
    BatteryPilotTheme(darkTheme = false) {
        AlertsContent(UserPreferences(repeatingLimitAlarmEnabled = true), {}, {}, {}, {}, {}, {}, {}, {}, {}, {})
    }
}

@Preview(showBackground = true, locale = "bn", name = "Alerts — Bengali")
@Composable
private fun AlertsBengaliPreview() {
    BatteryPilotTheme(darkTheme = true, useBengaliTypography = true) {
        AlertsContent(UserPreferences(repeatingLimitAlarmEnabled = true), {}, {}, {}, {}, {}, {}, {}, {}, {}, {})
    }
}
