package com.batterypilot.app.presentation.health

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.batterypilot.app.R
import com.batterypilot.app.di.AppContainer
import com.batterypilot.app.domain.model.DataSourceTag
import com.batterypilot.app.domain.model.UserPreferences
import com.batterypilot.app.presentation.components.CleanSectionCard
import com.batterypilot.app.presentation.components.LightweightLineChart
import com.batterypilot.app.presentation.components.MetricRowItem
import com.batterypilot.app.util.calculator.BatteryCalculators
import com.batterypilot.app.util.formatter.BatteryFormatters
import kotlinx.coroutines.launch

@Composable
fun HealthScreen(container: AppContainer) {
    val scope = rememberCoroutineScope()
    val snapshot by container.batteryEventMonitor.latestSnapshot.collectAsStateWithLifecycle()
    val prefs by container.preferencesRepository.preferences
        .collectAsStateWithLifecycle(initialValue = UserPreferences())
    val completedCapSessions by container.batteryRepository.observeCompletedCapacitySessions()
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val cumulativeChargedPct by container.batteryRepository.observeCumulativeChargedPercent()
        .collectAsStateWithLifecycle(initialValue = 0.0)
    val todayChargedPct by container.batteryRepository.observeTodayChargedPercent()
        .collectAsStateWithLifecycle(initialValue = 0.0)

    val detectedDesignMah = remember { container.batteryManagerReader.readSystemDesignCapacityMah() }
    val capabilities = remember { container.deviceCapabilityDetector.detect() }
    val health = remember(snapshot.levelPercent, prefs.manualDesignCapacityMah, completedCapSessions, snapshot.hardwareCycleCount, prefs.batteryReplacementDateMs) {
        container.calculateHealthUseCase(
            currentLevelPercent = snapshot.levelPercent,
            manualDesignCapacityMah = prefs.manualDesignCapacityMah,
            detectedDesignCapacityMah = detectedDesignMah,
            completedSessions = completedCapSessions,
            hardwareCycleCount = snapshot.hardwareCycleCount,
            replacementDateEpochMs = prefs.batteryReplacementDateMs
        )
    }

    var capacityInput by remember(prefs.manualDesignCapacityMah) {
        mutableStateOf(if (prefs.manualDesignCapacityMah > 0) prefs.manualDesignCapacityMah.toString() else "")
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = stringResource(R.string.health_title),
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onBackground
        )

        CleanSectionCard(
            title = stringResource(R.string.label_health_estimate),
            meta = health.confidence.name.replace("_", " ")
        ) {
            MetricRowItem(
                label = stringResource(R.string.label_health_percent),
                value = BatteryFormatters.formatPercent(health.healthPercent),
                sourceTag = health.estimatedCapacitySource
            )
            MetricRowItem(
                label = stringResource(R.string.label_estimated_capacity),
                value = BatteryFormatters.formatCapacityMah(health.estimatedFullCapacityMah),
                sourceTag = health.estimatedCapacitySource
            )
            MetricRowItem(
                label = stringResource(R.string.label_design_capacity),
                value = BatteryFormatters.formatCapacityMah(health.designCapacityMah),
                sourceTag = health.designCapacitySource
            )
            MetricRowItem(
                label = stringResource(R.string.label_remaining_capacity),
                value = BatteryFormatters.formatCapacityMah(health.remainingCapacityMah),
                sourceTag = DataSourceTag.ESTIMATED
            )
            MetricRowItem(
                label = stringResource(R.string.label_degradation),
                value = BatteryFormatters.formatPercent(health.degradationPercent),
                sourceTag = DataSourceTag.ESTIMATED
            )
            MetricRowItem(
                label = stringResource(R.string.label_sessions_analyzed),
                value = "${health.validSessionCount} (${health.totalAnalyzedDeltaPercent}% total gain)"
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Formula: Health (%) = (Estimated Full Charge Capacity / Design Capacity) × 100. Android does not expose true full-charge capacity directly on most devices.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Design capacity configuration
        CleanSectionCard(
            title = stringResource(R.string.section_design_capacity_config),
            meta = stringResource(R.string.source_manual)
        ) {
            OutlinedTextField(
                value = capacityInput,
                onValueChange = { capacityInput = it.filter { ch -> ch.isDigit() } },
                label = { Text("Design capacity (mAh)") },
                placeholder = { Text(if (capabilities.isDualCellFastChargeLikely) "4000" else "e.g. 4000") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        val parsed = capacityInput.toIntOrNull() ?: 0
                        scope.launch { container.preferencesRepository.setDesignCapacityMah(parsed) }
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Text(stringResource(R.string.action_save))
                }
                OutlinedButton(
                    onClick = {
                        scope.launch {
                            container.preferencesRepository.setBatteryReplacementDate(System.currentTimeMillis())
                        }
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Mark Replaced")
                }
            }
            if (prefs.batteryReplacementDateMs != null) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Battery replacement date: ${BatteryFormatters.formatTimestamp(prefs.batteryReplacementDateMs!!, "dd MMM yyyy")}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Capacity Trend Graph
        CleanSectionCard(title = stringResource(R.string.section_capacity_history)) {
            LightweightLineChart(
                points = health.capacityHistoryPoints,
                unitLabel = "mAh"
            )
        }

        // Equivalent Cycle Tracker
        CleanSectionCard(
            title = stringResource(R.string.section_cycle_tracker),
            meta = stringResource(R.string.source_estimated)
        ) {
            MetricRowItem(
                label = "Estimated equivalent cycles",
                value = String.format("%.2f cycles", BatteryCalculators.calculateEquivalentCycles(cumulativeChargedPct)),
                sourceTag = DataSourceTag.ESTIMATED
            )
            MetricRowItem(
                label = "Cumulative charge added",
                value = String.format("%.0f%%", cumulativeChargedPct)
            )
            MetricRowItem(
                label = "Today charge accumulation",
                value = String.format("%.0f%%", todayChargedPct)
            )
            MetricRowItem(
                label = "Hardware cycle count (OS)",
                value = snapshot.hardwareCycleCount?.toString() ?: "Not available",
                sourceTag = if (snapshot.hardwareCycleCount != null) DataSourceTag.MEASURED else DataSourceTag.UNAVAILABLE
            )
        }

        // Device compatibility notes detected dynamically for the current phone
        if (capabilities.notes.isNotEmpty()) {
            CleanSectionCard(title = "Device Compatibility (${capabilities.model})") {
                capabilities.notes.forEach { note ->
                    Text(
                        text = "• $note",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 3.dp)
                    )
                }
            }
        }
    }
}
