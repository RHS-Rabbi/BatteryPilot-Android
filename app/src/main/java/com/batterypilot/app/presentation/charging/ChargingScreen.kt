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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.batterypilot.app.R
import com.batterypilot.app.di.AppContainer
import com.batterypilot.app.domain.model.BatteryChargeStatus
import com.batterypilot.app.domain.model.UserPreferences
import com.batterypilot.app.presentation.components.CleanSectionCard
import com.batterypilot.app.presentation.components.MetricRowItem
import com.batterypilot.app.util.calculator.BatteryCalculators
import com.batterypilot.app.util.constants.BatteryConstants
import com.batterypilot.app.util.formatter.BatteryFormatters
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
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

    val speedCategory = BatteryCalculators.classifyChargingSpeed(snapshot.powerWatts, snapshot.plugType)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(stringResource(R.string.charging_title), style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onBackground)

        CleanSectionCard(
            title = if (snapshot.status == BatteryChargeStatus.CHARGING) "Charging in progress" else "Charger disconnected",
            meta = speedCategory.name.replace("_", " ")
        ) {
            LinearProgressIndicator(
                progress = { snapshot.levelPercent / 100f },
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
            )
            MetricRowItem("Battery level", "${snapshot.levelPercent}%")
            MetricRowItem("Charging current", snapshot.currentMa?.let { BatteryFormatters.formatCurrentMa(it) } ?: "Not available", animateValue = true)
            MetricRowItem("Charging voltage", snapshot.voltageMv?.let { BatteryFormatters.formatVoltage(it) } ?: "Not available")
            MetricRowItem("Estimated charging power", snapshot.powerWatts?.let { BatteryFormatters.formatPowerWatts(it) } ?: "Not available")
            MetricRowItem("Temperature", snapshot.temperatureC?.let { BatteryFormatters.formatTemperature(it, prefs.temperatureUnit) } ?: "Not available", animateValue = true)
            MetricRowItem("Estimated time to full", etaMinutes?.let { if (it >= 60) "${it / 60}h ${it % 60}m" else "${it}m" } ?: "Not available")
            if (activeSession != null) {
                MetricRowItem("Session gain", "${activeSession!!.startLevelPercent}% → ${activeSession!!.endLevelPercent}%")
                MetricRowItem("Duration", BatteryFormatters.formatDuration(activeSession!!.durationMs))
                MetricRowItem("Accumulated charge", BatteryFormatters.formatCapacityMah(activeSession!!.accumulatedChargeMah))
            }
            Text(
                text = "Note: BatteryPilot alerts you at target levels but cannot physically cut off charging hardware on standard Android devices.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp)
            )
        }

        // Repeating Charge-Limit Alarm
        CleanSectionCard(title = "Repeating Charge-Limit Alarm") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Repeat alarm every 5 min at limit", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                Switch(
                    checked = prefs.repeatingLimitAlarmEnabled,
                    onCheckedChange = { scope.launch { container.preferencesRepository.setRepeatingLimitAlarmEnabled(it) } }
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(70, 75, 80, 85, 90, 95, 100).forEach { target ->
                    FilterChip(
                        selected = prefs.chargeLimitAlarmPercent == target,
                        onClick = { scope.launch { container.preferencesRepository.setChargeLimitAlarmPercent(target) } },
                        label = { Text("$target%") }
                    )
                }
            }
        }

        // Charger & Cable Comparison Test
        CleanSectionCard(title = "Charger & Cable Comparison Test", meta = if (activeChargerTest != null) "Recording" else "${chargerTests.size} saved") {
            if (activeChargerTest != null) {
                MetricRowItem("Testing", activeChargerTest!!.label)
                MetricRowItem("Average power", activeChargerTest!!.averagePowerWatts?.let { BatteryFormatters.formatPowerWatts(it) } ?: "Not available")
                MetricRowItem("Peak current", activeChargerTest!!.peakCurrentMa?.let { BatteryFormatters.formatCurrentMa(it) } ?: "Not available")
                MetricRowItem("Temp rise", activeChargerTest!!.tempRiseC?.let { String.format("%+.1f °C", it) } ?: "Not available")
                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    onClick = {
                        scope.launch {
                            val snap = container.batteryManagerReader.readSnapshot(prefs = prefs)
                            container.batteryRepository.stopChargerTest(snap)
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Stop & Save Comparison") }
            } else {
                OutlinedTextField(
                    value = testLabel,
                    onValueChange = { testLabel = it },
                    label = { Text("Charger + cable name") },
                    placeholder = { Text("e.g. Stock 30W + USB-C A") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = {
                        scope.launch {
                            val snap = container.batteryManagerReader.readSnapshot(prefs = prefs)
                            container.batteryRepository.startChargerTest(testLabel.trim(), snap)
                            testLabel = ""
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Start Comparison Test") }
            }

            if (chargerTests.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                chargerTests.filter { !it.isActive }.take(8).forEach { item ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                            Text(
                                "${item.averagePowerWatts?.let { BatteryFormatters.formatPowerWatts(it) } ?: "N/A"} avg · Peak ${item.peakCurrentMa?.let { String.format("%.0f mA", it) } ?: "N/A"} · ΔT ${item.tempRiseC?.let { String.format("%+.1f°C", it) } ?: "N/A"}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        TextButton(onClick = { scope.launch { container.batteryRepository.deleteChargerTest(item.id) } }) {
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
                        selected = prefs.enabledChargingAlerts.contains(target),
                        onClick = { scope.launch { container.preferencesRepository.toggleChargingAlert(target) } },
                        label = { Text("$target%") }
                    )
                }
            }
        }

        CleanSectionCard(title = stringResource(R.string.section_session_history), meta = "${sessions.size} recorded") {
            if (sessions.isEmpty()) {
                Text(stringResource(R.string.empty_charging_sessions), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
