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
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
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
import com.batterypilot.app.presentation.components.PrimaryPillButton
import com.batterypilot.app.presentation.components.SecondaryPillButton
import com.batterypilot.app.presentation.components.SettingRow
import com.batterypilot.app.presentation.components.StatTile
import com.batterypilot.app.presentation.components.StatTileRow
import com.batterypilot.app.presentation.theme.BatteryPilotTheme
import com.batterypilot.app.presentation.theme.BpDimens
import com.batterypilot.app.presentation.theme.LocalBpColors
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
        onToggleRepeatingAlarm = { scope.launch { container.preferencesRepository.setRepeatingLimitAlarmEnabled(it) } },
        onSelectLimitPercent = { scope.launch { container.preferencesRepository.setChargeLimitAlarmPercent(it) } },
        onToggleAlertTarget = { scope.launch { container.preferencesRepository.toggleChargingAlert(it) } },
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
        onDeleteChargerTest = { scope.launch { container.batteryRepository.deleteChargerTest(it) } }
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
    val bpColors = LocalBpColors.current
    val isCharging = snapshot.status == BatteryChargeStatus.CHARGING
    val notAvailable = stringResource(R.string.label_not_available)
    val speedCategory = BatteryCalculators.classifyChargingSpeed(snapshot.powerWatts, snapshot.plugType)
    val etaLabel = when {
        !isCharging -> "${snapshot.levelPercent}% · ${stringResource(R.string.status_not_charging)}"
        etaMinutes == null -> "${snapshot.levelPercent}% · ETA N/A"
        etaMinutes >= 60 -> "${snapshot.levelPercent}% · full in ${etaMinutes / 60}h ${etaMinutes % 60}m"
        else -> "${snapshot.levelPercent}% · full in $etaMinutes min"
    }
    val powerPrimary = snapshot.powerWatts?.let { String.format(Locale.US, "%.1f W", it) } ?: "N/A"
    val latestSession = activeSession ?: sessions.firstOrNull()
    val powerBars = remember(sessions) {
        sessions
            .filter { (it.averagePowerWatts ?: 0.0) > 0.0 }
            .take(6)
            .reversed()
            .mapIndexed { idx, s ->
                BarDatum(
                    label = "S${idx + 1}",
                    value = (s.averagePowerWatts ?: 0.0).toFloat()
                )
            }
    }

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
            title = "Charging",
            subtitle = if (isCharging) speedCategory.name.replace("_", " ").lowercase().replaceFirstChar { it.uppercase() } else "Not charging"
        )

        Spacer(modifier = Modifier.height(2.dp))
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            BatteryRing(
                progress = snapshot.levelPercent / 100f,
                primaryText = powerPrimary,
                secondaryText = etaLabel,
                isCharging = isCharging,
                isWarning = false,
                size = BpDimens.RingSize
            )
        }
        Spacer(modifier = Modifier.height(4.dp))

        StatTileRow(
            left = { mod ->
                StatTile(
                    label = "Current",
                    value = snapshot.currentMa?.let { String.format(Locale.US, "%.0f mA", kotlin.math.abs(it)) } ?: notAvailable,
                    animateValue = true,
                    modifier = mod
                )
            },
            right = { mod ->
                StatTile(
                    label = "Voltage",
                    value = snapshot.voltageMv?.let { BatteryFormatters.formatVoltage(it) } ?: notAvailable,
                    modifier = mod
                )
            }
        )

        StatTileRow(
            left = { mod ->
                StatTile(
                    label = "Temperature",
                    value = snapshot.temperatureC?.let { BatteryFormatters.formatTemperature(it, temperatureUnit) } ?: notAvailable,
                    valueColor = if (snapshot.temperatureC != null) bpColors.warningOrange else null,
                    animateValue = true,
                    modifier = mod
                )
            },
            right = { mod ->
                StatTile(
                    label = "Duration",
                    value = latestSession?.let { BatteryFormatters.formatDuration(it.durationMs) } ?: notAvailable,
                    modifier = mod
                )
            }
        )

        // Exact 2-row summary card matching Charging_9a591963.png
        CleanSectionCard {
            MetricRowItem("Alarm at", "$chargeLimitAlarmPercent%")
            MetricRowItem("Started at", latestSession?.let { "${it.startLevelPercent}%" } ?: notAvailable)
        }

        BarChartCard(
            title = "Charging power",
            data = powerBars,
            unitLabel = "W"
        )

        // Below-fold controls
        CleanSectionCard(title = "Repeating charge-limit alarm") {
            SettingRow(
                title = "Repeat every 5 min at limit",
                trailing = { Switch(checked = repeatingLimitAlarmEnabled, onCheckedChange = onToggleRepeatingAlarm) }
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(70, 75, 80, 85, 90, 95, 100).forEach { target ->
                    FilterChip(
                        selected = chargeLimitAlarmPercent == target,
                        onClick = { onSelectLimitPercent(target) },
                        label = { Text("$target%") },
                        modifier = Modifier.heightIn(min = BpDimens.MinTouchTarget)
                    )
                }
            }
        }

        CleanSectionCard(title = "Charger & cable test", meta = if (activeChargerTest != null) "Recording" else "${chargerTests.size} saved") {
            if (activeChargerTest != null) {
                MetricRowItem("Testing", activeChargerTest.label)
                MetricRowItem("Average power", activeChargerTest.averagePowerWatts?.let { BatteryFormatters.formatPowerWatts(it) } ?: notAvailable)
                MetricRowItem("Peak current", activeChargerTest.peakCurrentMa?.let { BatteryFormatters.formatCurrentMa(it) } ?: notAvailable)
                MetricRowItem("Temp rise", activeChargerTest.tempRiseC?.let { String.format(Locale.US, "%+.1f °C", it) } ?: notAvailable)
                Spacer(modifier = Modifier.height(10.dp))
                PrimaryPillButton(text = "Stop & save comparison", onClick = onStopChargerTest)
            } else {
                OutlinedTextField(
                    value = testLabel,
                    onValueChange = onTestLabelChange,
                    label = { Text("Charger + cable name") },
                    placeholder = { Text("e.g. Stock 30W + USB-C A") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(10.dp))
                SecondaryPillButton(text = "Start comparison test", onClick = onStartChargerTest)
            }
            if (chargerTests.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                chargerTests.filter { !it.isActive }.take(8).forEach { item ->
                    Row(
                        modifier = Modifier.fillMaxWidth().heightIn(min = BpDimens.MinTouchTarget),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                            Text(
                                "${item.averagePowerWatts?.let { BatteryFormatters.formatPowerWatts(it) } ?: "N/A"} avg · Peak ${item.peakCurrentMa?.let { String.format(Locale.US, "%.0f mA", it) } ?: "N/A"}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        TextButton(onClick = { onDeleteChargerTest(item.id) }) { Text("Remove") }
                    }
                }
            }
        }

        CleanSectionCard(title = stringResource(R.string.section_charging_alerts)) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BatteryConstants.CHARGING_ALERT_TARGETS.forEach { target ->
                    FilterChip(
                        selected = enabledChargingAlerts.contains(target),
                        onClick = { onToggleAlertTarget(target) },
                        label = { Text("$target%") },
                        modifier = Modifier.heightIn(min = BpDimens.MinTouchTarget)
                    )
                }
            }
        }

        CleanSectionCard(title = stringResource(R.string.section_session_history), meta = "${sessions.size} recorded") {
            if (sessions.isEmpty()) {
                Text(stringResource(R.string.empty_charging_sessions), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                sessions.take(10).forEach { s ->
                    MetricRowItem(
                        label = "${BatteryFormatters.formatTimestamp(s.startTimeMs, "dd MMM HH:mm")} · ${s.startLevelPercent}%→${s.endLevelPercent}%",
                        value = "${BatteryFormatters.formatDuration(s.durationMs)} · ${s.averagePowerWatts?.let { BatteryFormatters.formatPowerWatts(it) } ?: "N/A"}"
                    )
                }
            }
        }

        Text(
            text = "BatteryPilot alerts you at target levels but cannot physically cut off charging hardware on standard Android devices.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 4.dp)
        )
    }
}

private fun previewChSnap() = BatterySnapshot(0, 1_735_400_000_000L, 78, BatteryChargeStatus.CHARGING, BatteryPlugType.AC, 36.1f, 4120, 3450.0, 3100.0, 14.2, "Li-ion", true)
private fun previewChActive() = ChargingSession(0, 1_735_400_000_000L - 42L * 60_000L, null, 32, 78, BatteryPlugType.AC, 2900.0, 3450.0, 4120, 14.2, 36.1f, 34.5f, 1750.0, null, ChargeSpeedCategory.FAST, true, true)
private fun previewChSessions(): List<ChargingSession> {
    val now = 1_735_400_000_000L
    return listOf(14.2, 13.8, 12.1, 10.6, 8.9, 6.2).mapIndexed { i, w ->
        ChargingSession(i.toLong() + 1, now - (6 - i) * 86_400_000L, now - (6 - i) * 86_400_000L + 2_400_000L, 32, 80, BatteryPlugType.AC, 2500.0, 3400.0, 4120, w, 36f, 34f, 1800.0, 3640.0, ChargeSpeedCategory.FAST, false, true)
    }
}

@Preview(showBackground = true, name = "Charging — Dark")
@Composable
private fun ChargingDarkPreview() {
    BatteryPilotTheme(darkTheme = true) {
        ChargingContent(previewChSnap(), TemperatureUnit.CELSIUS, previewChActive(), previewChSessions(), 31, true, 80, setOf(20, 80, 90, 100), null, emptyList(), "", {}, {}, {}, {}, {}, {}, {})
    }
}

@Preview(showBackground = true, name = "Charging — Light")
@Composable
private fun ChargingLightPreview() {
    BatteryPilotTheme(darkTheme = false) {
        ChargingContent(previewChSnap(), TemperatureUnit.CELSIUS, previewChActive(), previewChSessions(), 31, true, 80, setOf(20, 80, 90, 100), null, emptyList(), "", {}, {}, {}, {}, {}, {}, {})
    }
}

@Preview(showBackground = true, locale = "bn", name = "Charging — Bengali")
@Composable
private fun ChargingBengaliPreview() {
    BatteryPilotTheme(darkTheme = true, useBengaliTypography = true) {
        ChargingContent(previewChSnap(), TemperatureUnit.CELSIUS, previewChActive(), previewChSessions(), 31, true, 80, setOf(20, 80, 90, 100), null, emptyList(), "", {}, {}, {}, {}, {}, {}, {})
    }
}
