package com.batterypilot.app.presentation.charging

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
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.batterypilot.app.R
import com.batterypilot.app.di.AppContainer
import com.batterypilot.app.domain.model.BatteryChargeStatus
import com.batterypilot.app.domain.model.BatteryPlugType
import com.batterypilot.app.domain.model.BatterySnapshot
import com.batterypilot.app.domain.model.ChargeSpeedCategory
import com.batterypilot.app.domain.model.ChargerCableTest
import com.batterypilot.app.domain.model.ChargingSession
import com.batterypilot.app.domain.model.TemperatureUnit
import com.batterypilot.app.domain.model.UserPreferences
import com.batterypilot.app.presentation.components.BarChartCard
import com.batterypilot.app.presentation.components.BarDatum
import com.batterypilot.app.presentation.components.BatteryRing
import com.batterypilot.app.presentation.components.CleanSectionCard
import com.batterypilot.app.presentation.components.MetricRowItem
import com.batterypilot.app.presentation.components.PageHeader
import com.batterypilot.app.presentation.components.SettingRow
import com.batterypilot.app.presentation.components.StatTile
import com.batterypilot.app.presentation.components.StatTileRow
import com.batterypilot.app.presentation.theme.BatteryPilotTheme
import com.batterypilot.app.util.calculator.BatteryCalculators
import com.batterypilot.app.util.constants.BatteryConstants
import com.batterypilot.app.util.formatter.BatteryFormatters
import kotlinx.coroutines.launch
import java.util.Locale

@Composable
fun ChargingScreen(container: AppContainer) {
    val scope = rememberCoroutineScope()
    val snapshot by container.batteryEventMonitor.latestSnapshot.collectAsStateWithLifecycle()
    val prefs by container.preferencesRepository.preferences
        .collectAsStateWithLifecycle(initialValue = UserPreferences())
    val activeSession by container.batteryRepository.observeActiveChargingSession()
        .collectAsStateWithLifecycle(initialValue = null)
    val sessions by container.batteryRepository.observeChargingSessions()
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val activeChargerTest by container.batteryRepository.observeActiveChargerTest()
        .collectAsStateWithLifecycle(initialValue = null)
    val chargerTests by container.batteryRepository.observeChargerTests()
        .collectAsStateWithLifecycle(initialValue = emptyList())

    var testLabel by remember { mutableStateOf("") }

    val designCap = if (prefs.manualDesignCapacityMah > 0) prefs.manualDesignCapacityMah.toDouble()
    else remember { container.batteryManagerReader.readSystemDesignCapacityMah() }

    val etaMinutes = if (snapshot.status == BatteryChargeStatus.CHARGING) {
        BatteryCalculators.estimateTimeToFullMinutes(
            currentPercent = snapshot.levelPercent,
            fullCapacityMah = designCap,
            chargingCurrentMa = snapshot.currentMa
        )
    } else null

    ChargingContent(
        snapshot = snapshot,
        temperatureUnit = prefs.temperatureUnit,
        activeSession = activeSession,
        sessions = sessions,
        etaMinutes = etaMinutes,
        repeatingLimitAlarmEnabled = prefs.repeatingLimitAlarmEnabled,
        chargeLimitAlarmPercent = prefs.chargeLimitAlarmPercent,
        enabledChargingAlerts = prefs.enabledChargingAlerts,
        activeChargerTest = activeChargerTest,
        chargerTests = chargerTests,
        testLabel = testLabel,
        onTestLabelChange = { testLabel = it },
        onToggleRepeatingAlarm = { enabled ->
            scope.launch { container.preferencesRepository.setRepeatingLimitAlarmEnabled(enabled) }
        },
        onSelectLimitPercent = { target ->
            scope.launch { container.preferencesRepository.setChargeLimitAlarmPercent(target) }
        },
        onToggleAlertTarget = { target ->
            scope.launch { container.preferencesRepository.toggleChargingAlert(target) }
        },
        onStartChargerTest = {
            scope.launch {
                val snap = container.batteryManagerReader.readSnapshot(prefs = prefs)
                container.batteryRepository.startChargerTest(testLabel.trim(), snap)
                testLabel = ""
            }
        },
        onStopChargerTest = {
            scope.launch {
                val snap = container.batteryManagerReader.readSnapshot(prefs = prefs)
                container.batteryRepository.stopChargerTest(snap)
            }
        },
        onDeleteChargerTest = { id ->
            scope.launch { container.batteryRepository.deleteChargerTest(id) }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ChargingContent(
    snapshot: BatterySnapshot,
    temperatureUnit: TemperatureUnit,
    activeSession: ChargingSession?,
    sessions: List<ChargingSession>,
    etaMinutes: Int?,
    repeatingLimitAlarmEnabled: Boolean,
    chargeLimitAlarmPercent: Int,
    enabledChargingAlerts: Set<Int>,
    activeChargerTest: ChargerCableTest?,
    chargerTests: List<ChargerCableTest>,
    testLabel: String,
    onTestLabelChange: (String) -> Unit,
    onToggleRepeatingAlarm: (Boolean) -> Unit,
    onSelectLimitPercent: (Int) -> Unit,
    onToggleAlertTarget: (Int) -> Unit,
    onStartChargerTest: () -> Unit,
    onStopChargerTest: () -> Unit,
    onDeleteChargerTest: (Long) -> Unit
) {
    val isCharging = snapshot.status == BatteryChargeStatus.CHARGING
    val speedCategory = BatteryCalculators.classifyChargingSpeed(snapshot.powerWatts, snapshot.plugType)
    val etaLabel = when {
        !isCharging -> "Not charging"
        etaMinutes == null -> "ETA N/A"
        etaMinutes >= 60 -> "${etaMinutes / 60}h ${etaMinutes % 60}m to full"
        else -> "${etaMinutes}m to full"
    }
    val powerPrimary = snapshot.powerWatts?.let { String.format(Locale.US, "%.1f W", it) } ?: "N/A"
    val latestSession = activeSession ?: sessions.firstOrNull()
    val powerBars = remember(sessions) {
        sessions
            .filter { (it.averagePowerWatts ?: 0.0) > 0.0 }
            .take(7)
            .reversed()
            .mapIndexed { idx, s ->
                BarDatum(
                    label = BatteryFormatters.formatTimestamp(s.startTimeMs, "d/M").ifBlank { "S${idx + 1}" },
                    value = (s.averagePowerWatts ?: 0.0).toFloat()
                )
            }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        PageHeader(
            title = stringResource(R.string.charging_title),
            subtitle = if (isCharging) "${speedCategory.name.replace("_", " ")} · ${snapshot.levelPercent}%" else "Charger disconnected · ${snapshot.levelPercent}%"
        )

        // Hero charging ring showing watts & time to full
        CleanSectionCard {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                BatteryRing(
                    progress = snapshot.levelPercent / 100f,
                    primaryText = powerPrimary,
                    secondaryText = etaLabel,
                    isCharging = isCharging,
                    isWarning = (snapshot.temperatureC ?: 0f) >= 42f,
                    size = 190.dp
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Note: BatteryPilot alerts you at target levels but cannot physically cut off charging hardware on standard Android devices.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // 2-column stat tile grid: current, voltage, temperature, duration, alarm level, start %
        StatTileRow(
            left = { mod ->
                StatTile(
                    label = "Current",
                    value = snapshot.currentMa?.let { BatteryFormatters.formatCurrentMa(it) } ?: "Not available",
                    caption = "Live estimate",
                    animateValue = true,
                    modifier = mod
                )
            },
            right = { mod ->
                StatTile(
                    label = "Voltage",
                    value = snapshot.voltageMv?.let { BatteryFormatters.formatVoltage(it) } ?: "Not available",
                    caption = "Measured",
                    modifier = mod
                )
            }
        )

        StatTileRow(
            left = { mod ->
                StatTile(
                    label = "Temperature",
                    value = snapshot.temperatureC?.let { BatteryFormatters.formatTemperature(it, temperatureUnit) } ?: "Not available",
                    isWarning = (snapshot.temperatureC ?: 0f) >= 42f,
                    animateValue = true,
                    modifier = mod
                )
            },
            right = { mod ->
                StatTile(
                    label = "Duration",
                    value = latestSession?.let { BatteryFormatters.formatDuration(it.durationMs) } ?: "Not available",
                    caption = if (activeSession != null) "Active session" else "Last session",
                    modifier = mod
                )
            }
        )

        StatTileRow(
            left = { mod ->
                StatTile(
                    label = "Alarm Level",
                    value = "$chargeLimitAlarmPercent%",
                    caption = if (repeatingLimitAlarmEnabled) "Repeat ON" else "Repeat OFF",
                    modifier = mod
                )
            },
            right = { mod ->
                StatTile(
                    label = "Start %",
                    value = latestSession?.let { "${it.startLevelPercent}%" } ?: "Not available",
                    caption = latestSession?.let { "Ended ${it.endLevelPercent}%" },
                    modifier = mod
                )
            }
        )

        // Charging power bar chart
        BarChartCard(
            title = "Charging Power History",
            subtitle = "Avg watts per session",
            data = powerBars,
            unitLabel = "W"
        )

        // Repeating Charge-Limit Alarm
        CleanSectionCard(title = "Repeating Charge-Limit Alarm") {
            SettingRow(
                title = "Repeat alarm every 5 min at limit",
                subtitle = "Snooze or dismiss directly from the alert notification",
                trailing = {
                    Switch(
                        checked = repeatingLimitAlarmEnabled,
                        onCheckedChange = onToggleRepeatingAlarm
                    )
                }
            )
            Spacer(modifier = Modifier.height(6.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(70, 75, 80, 85, 90, 95, 100).forEach { target ->
                    FilterChip(
                        selected = chargeLimitAlarmPercent == target,
                        onClick = { onSelectLimitPercent(target) },
                        label = { Text("$target%") },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }
        }

        // Charger & Cable Comparison Test
        CleanSectionCard(
            title = "Charger & Cable Comparison Test",
            meta = if (activeChargerTest != null) "Recording" else "${chargerTests.size} saved"
        ) {
            if (activeChargerTest != null) {
                MetricRowItem("Testing", activeChargerTest.label)
                MetricRowItem("Average power", activeChargerTest.averagePowerWatts?.let { BatteryFormatters.formatPowerWatts(it) } ?: "Not available")
                MetricRowItem("Peak current", activeChargerTest.peakCurrentMa?.let { BatteryFormatters.formatCurrentMa(it) } ?: "Not available")
                MetricRowItem("Temp rise", activeChargerTest.tempRiseC?.let { String.format(Locale.US, "%+.1f °C", it) } ?: "Not available")
                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    onClick = onStopChargerTest,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) { Text("Stop & Save Comparison") }
            } else {
                OutlinedTextField(
                    value = testLabel,
                    onValueChange = onTestLabelChange,
                    label = { Text("Charger + cable name") },
                    placeholder = { Text("e.g. Stock 30W + USB-C A") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = onStartChargerTest,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) { Text("Start Comparison Test") }
            }

            if (chargerTests.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                chargerTests.filter { !it.isActive }.take(8).forEach { item ->
                    Row(
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                            Text(
                                "${item.averagePowerWatts?.let { BatteryFormatters.formatPowerWatts(it) } ?: "N/A"} avg · Peak ${item.peakCurrentMa?.let { String.format(Locale.US, "%.0f mA", it) } ?: "N/A"} · ΔT ${item.tempRiseC?.let { String.format(Locale.US, "%+.1f°C", it) } ?: "N/A"}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        TextButton(onClick = { onDeleteChargerTest(item.id) }) {
                            Text("Remove")
                        }
                    }
                }
            }
        }

        // Configurable one-shot charging alerts
        CleanSectionCard(title = stringResource(R.string.section_charging_alerts)) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                BatteryConstants.CHARGING_ALERT_TARGETS.forEach { target ->
                    FilterChip(
                        selected = enabledChargingAlerts.contains(target),
                        onClick = { onToggleAlertTarget(target) },
                        label = { Text("$target%") },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }
        }

        CleanSectionCard(title = stringResource(R.string.section_session_history), meta = "${sessions.size} recorded") {
            if (sessions.isEmpty()) {
                Text(
                    stringResource(R.string.empty_charging_sessions),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                sessions.take(12).forEach { s ->
                    MetricRowItem(
                        label = "${BatteryFormatters.formatTimestamp(s.startTimeMs, "dd MMM HH:mm")} · ${s.startLevelPercent}%→${s.endLevelPercent}%",
                        value = "${BatteryFormatters.formatDuration(s.durationMs)} · ${s.averagePowerWatts?.let { BatteryFormatters.formatPowerWatts(it) } ?: "N/A"}"
                    )
                }
            }
        }
    }
}

@Preview(showBackground = true, name = "Charging — Dark (Sample Preview)")
@Composable
private fun ChargingScreenPreview() {
    val now = 1_735_400_000_000L
    BatteryPilotTheme(darkTheme = true) {
        ChargingContent(
            snapshot = BatterySnapshot(
                timestampMs = now,
                levelPercent = 64,
                status = BatteryChargeStatus.CHARGING,
                plugType = BatteryPlugType.AC,
                temperatureC = 35.8f,
                voltageMv = 4210,
                currentMa = 3200.0,
                chargeCounterMah = 3100.0,
                powerWatts = 13.5,
                technology = "Li-ion",
                isScreenOn = true
            ),
            temperatureUnit = TemperatureUnit.CELSIUS,
            activeSession = ChargingSession(
                startTimeMs = now - 22L * 60_000L,
                endTimeMs = null,
                startLevelPercent = 28,
                endLevelPercent = 64,
                plugType = BatteryPlugType.AC,
                averageCurrentMa = 2900.0,
                peakCurrentMa = 3400.0,
                averageVoltageMv = 4190,
                averagePowerWatts = 12.1,
                maxTemperatureC = 36.4f,
                averageTemperatureC = 35.0f,
                accumulatedChargeMah = 1750.0,
                estimatedFullCapacityMah = null,
                speedCategory = ChargeSpeedCategory.FAST,
                isActive = true,
                usedHardwareChargeCounter = true
            ),
            sessions = listOf(
                ChargingSession(1, now - 86_400_000L * 3, now - 86_400_000L * 3 + 3_000_000L, 20, 80, BatteryPlugType.AC, 2400.0, 3100.0, 4120, 9.9, 36f, 34f, 2200.0, 4450.0, ChargeSpeedCategory.FAST, false, true),
                ChargingSession(2, now - 86_400_000L * 2, now - 86_400_000L * 2 + 2_400_000L, 30, 85, BatteryPlugType.AC, 2900.0, 3500.0, 4180, 12.1, 37f, 35f, 2100.0, 4460.0, ChargeSpeedCategory.FAST, false, true),
                ChargingSession(3, now - 86_400_000L, now - 86_400_000L + 2_800_000L, 22, 80, BatteryPlugType.AC, 2700.0, 3300.0, 4150, 11.2, 36.5f, 34.5f, 2150.0, 4440.0, ChargeSpeedCategory.FAST, false, true)
            ),
            etaMinutes = 34,
            repeatingLimitAlarmEnabled = true,
            chargeLimitAlarmPercent = 80,
            enabledChargingAlerts = setOf(20, 80, 90, 100),
            activeChargerTest = null,
            chargerTests = emptyList(),
            testLabel = "",
            onTestLabelChange = {},
            onToggleRepeatingAlarm = {},
            onSelectLimitPercent = {},
            onToggleAlertTarget = {},
            onStartChargerTest = {},
            onStopChargerTest = {},
            onDeleteChargerTest = {}
        )
    }
}
