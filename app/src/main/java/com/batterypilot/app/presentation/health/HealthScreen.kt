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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.batterypilot.app.R
import com.batterypilot.app.di.AppContainer
import com.batterypilot.app.domain.model.BatteryHealthEstimate
import com.batterypilot.app.domain.model.ConfidenceLevel
import com.batterypilot.app.domain.model.DataSourceTag
import com.batterypilot.app.domain.model.DeviceCapabilities
import com.batterypilot.app.domain.model.HistoryPoint
import com.batterypilot.app.domain.model.UserPreferences
import com.batterypilot.app.presentation.components.BarChartCard
import com.batterypilot.app.presentation.components.BarDatum
import com.batterypilot.app.presentation.components.BatteryRing
import com.batterypilot.app.presentation.components.CleanSectionCard
import com.batterypilot.app.presentation.components.MetricRowItem
import com.batterypilot.app.presentation.components.PageHeader
import com.batterypilot.app.presentation.components.PrimaryPillButton
import com.batterypilot.app.presentation.components.SecondaryPillButton
import com.batterypilot.app.presentation.components.StatTile
import com.batterypilot.app.presentation.components.StatTileRow
import com.batterypilot.app.presentation.theme.BatteryPilotTheme
import com.batterypilot.app.presentation.theme.BpDimens
import com.batterypilot.app.util.calculator.BatteryCalculators
import com.batterypilot.app.util.formatter.BatteryFormatters
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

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
    val health = remember(
        snapshot.levelPercent,
        prefs.manualDesignCapacityMah,
        completedCapSessions,
        snapshot.hardwareCycleCount,
        prefs.batteryReplacementDateMs
    ) {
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

    HealthContent(
        health = health,
        hardwareCycleCount = snapshot.hardwareCycleCount,
        cumulativeChargedPct = cumulativeChargedPct,
        todayChargedPct = todayChargedPct,
        capacityInput = capacityInput,
        replacementDateMs = prefs.batteryReplacementDateMs,
        capabilities = capabilities,
        onCapacityInputChange = { capacityInput = it.filter { ch -> ch.isDigit() } },
        onSaveDesignCapacity = {
            val parsed = capacityInput.toIntOrNull() ?: 0
            scope.launch { container.preferencesRepository.setDesignCapacityMah(parsed) }
        },
        onMarkReplaced = {
            scope.launch {
                container.preferencesRepository.setBatteryReplacementDate(System.currentTimeMillis())
            }
        }
    )
}

@Composable
internal fun HealthContent(
    health: BatteryHealthEstimate,
    hardwareCycleCount: Int?,
    cumulativeChargedPct: Double,
    todayChargedPct: Double,
    capacityInput: String,
    replacementDateMs: Long?,
    capabilities: DeviceCapabilities,
    onCapacityInputChange: (String) -> Unit,
    onSaveDesignCapacity: () -> Unit,
    onMarkReplaced: () -> Unit
) {
    val sixMonthBars = remember(health.capacityHistoryPoints) {
        bucketCapacityByMonth(health.capacityHistoryPoints)
    }
    val equivalentCycles = BatteryCalculators.calculateEquivalentCycles(cumulativeChargedPct)
    val confidenceLabel = health.confidence.name.replace("_", " ")
    val healthProgress = ((health.healthPercent ?: 0.0) / 100.0).toFloat()
    val isLowHealth = (health.healthPercent ?: 100.0) < 80.0
    val notAvailable = stringResource(R.string.label_not_available)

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
            title = stringResource(R.string.health_title),
            subtitle = "Confidence: $confidenceLabel"
        )

        CleanSectionCard {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                BatteryRing(
                    progress = healthProgress,
                    primaryText = health.healthPercent?.let { BatteryFormatters.formatPercent(it) } ?: "N/A",
                    secondaryText = confidenceLabel,
                    isCharging = false,
                    isWarning = isLowHealth,
                    size = BpDimens.RingSize
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Formula: (Estimated Full Charge ÷ Design Capacity) × 100",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        StatTileRow(
            left = { mod ->
                StatTile(
                    label = stringResource(R.string.label_estimated_capacity),
                    value = health.estimatedFullCapacityMah
                        ?.takeIf { it > 0.0 }
                        ?.let { BatteryFormatters.formatCapacityMah(it) } ?: notAvailable,
                    caption = health.estimatedCapacitySource.name.lowercase().replaceFirstChar { it.uppercase() },
                    modifier = mod
                )
            },
            right = { mod ->
                StatTile(
                    label = stringResource(R.string.label_design_capacity),
                    value = health.designCapacityMah
                        ?.takeIf { it > 0.0 }
                        ?.let { BatteryFormatters.formatCapacityMah(it) } ?: notAvailable,
                    caption = health.designCapacitySource.name.lowercase().replaceFirstChar { it.uppercase() },
                    modifier = mod
                )
            }
        )

        StatTileRow(
            left = { mod ->
                StatTile(
                    label = "Cycles (OS)",
                    value = hardwareCycleCount?.toString() ?: notAvailable,
                    caption = "Est. ${String.format(Locale.US, "%.1f", equivalentCycles)} eq.",
                    modifier = mod
                )
            },
            right = { mod ->
                StatTile(
                    label = stringResource(R.string.label_sessions_analyzed),
                    value = "${health.validSessionCount}",
                    caption = "${health.totalAnalyzedDeltaPercent}% total gain",
                    modifier = mod
                )
            }
        )

        BarChartCard(
            title = "6-Month Capacity Trend",
            subtitle = "mAh estimate",
            data = sixMonthBars,
            unitLabel = "mAh"
        )

        CleanSectionCard(title = "Health Breakdown") {
            MetricRowItem(
                label = stringResource(R.string.label_remaining_capacity),
                value = health.remainingCapacityMah?.takeIf { it > 0.0 }?.let { BatteryFormatters.formatCapacityMah(it) } ?: notAvailable,
                sourceTag = DataSourceTag.ESTIMATED
            )
            MetricRowItem(
                label = stringResource(R.string.label_degradation),
                value = health.degradationPercent?.let { BatteryFormatters.formatPercent(it) } ?: notAvailable,
                sourceTag = DataSourceTag.ESTIMATED
            )
            MetricRowItem(
                label = "Estimated equivalent cycles",
                value = String.format(Locale.US, "%.2f cycles", equivalentCycles),
                sourceTag = DataSourceTag.ESTIMATED
            )
            MetricRowItem(
                label = "Cumulative charge added",
                value = String.format(Locale.US, "%.0f%%", cumulativeChargedPct)
            )
            MetricRowItem(
                label = "Today charge accumulation",
                value = String.format(Locale.US, "%.0f%%", todayChargedPct)
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Android does not expose true full-charge capacity directly on most devices. Cycle count from OS is only available on Android 14+ when supported by firmware.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        CleanSectionCard(
            title = stringResource(R.string.section_design_capacity_config),
            meta = stringResource(R.string.source_manual)
        ) {
            OutlinedTextField(
                value = capacityInput,
                onValueChange = onCapacityInputChange,
                label = { Text("Design capacity (mAh)") },
                placeholder = { Text(if (capabilities.isDualCellFastChargeLikely) "e.g. 4000" else "e.g. 5000") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PrimaryPillButton(
                    text = stringResource(R.string.action_save),
                    onClick = onSaveDesignCapacity,
                    modifier = Modifier.weight(1f)
                )
                SecondaryPillButton(
                    text = "Mark Replaced",
                    onClick = onMarkReplaced,
                    modifier = Modifier.weight(1f)
                )
            }
            if (replacementDateMs != null) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Battery replacement date: ${BatteryFormatters.formatTimestamp(replacementDateMs, "dd MMM yyyy")}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (capabilities.notes.isNotEmpty()) {
            CleanSectionCard(title = "Device Compatibility (${capabilities.model})") {
                capabilities.notes.forEach { note ->
                    Text(
                        text = "• $note",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 3.dp)
                    )
                }
            }
        }
    }
}

private fun bucketCapacityByMonth(points: List<HistoryPoint>): List<BarDatum> {
    if (points.isEmpty()) return emptyList()
    val fmt = SimpleDateFormat("MMM", Locale.US)
    val yearMonthFmt = SimpleDateFormat("yyyy-MM", Locale.US)
    return points
        .groupBy { yearMonthFmt.format(Date(it.timestampMs)) }
        .toSortedMap()
        .entries
        .toList()
        .takeLast(6)
        .map { (_, items) ->
            val avg = items.map { it.value }.average().toFloat()
            BarDatum(label = fmt.format(Date(items.first().timestampMs)), value = avg)
        }
}

private fun previewHealthEstimate(): BatteryHealthEstimate {
    val now = 1_735_400_000_000L
    val monthMs = 30L * 24 * 3_600_000L
    return BatteryHealthEstimate(
        designCapacityMah = 5000.0,
        designCapacitySource = DataSourceTag.MANUAL,
        estimatedFullCapacityMah = 4480.0,
        estimatedCapacitySource = DataSourceTag.ESTIMATED,
        healthPercent = 89.6,
        remainingCapacityMah = 3490.0,
        confidence = ConfidenceLevel.HIGH,
        validSessionCount = 14,
        totalAnalyzedDeltaPercent = 640,
        degradationPercent = 10.4,
        capacityHistoryPoints = listOf(
            HistoryPoint(now - 5 * monthMs, 4680.0),
            HistoryPoint(now - 4 * monthMs, 4640.0),
            HistoryPoint(now - 3 * monthMs, 4600.0),
            HistoryPoint(now - 2 * monthMs, 4560.0),
            HistoryPoint(now - 1 * monthMs, 4510.0),
            HistoryPoint(now, 4480.0)
        ),
        hardwareCycleCount = 248,
        replacementDateEpochMs = null
    )
}

private fun previewHealthCapabilities() = DeviceCapabilities(
    model = "Preview Device",
    manufacturer = "Sample OEM",
    androidVersion = "14",
    sdkInt = 34,
    supportsCurrentNow = true,
    supportsCurrentAverage = true,
    supportsChargeCounter = true,
    supportsCycleCountApi = true,
    isDualCellFastChargeLikely = false,
    notes = listOf("Preview-only sample data shown in design mode.")
)

@Preview(showBackground = true, name = "Health — Dark")
@Composable
private fun HealthDarkPreview() {
    BatteryPilotTheme(darkTheme = true) {
        HealthContent(previewHealthEstimate(), 248, 24500.0, 42.0, "5000", null, previewHealthCapabilities(), {}, {}, {})
    }
}

@Preview(showBackground = true, name = "Health — Light")
@Composable
private fun HealthLightPreview() {
    BatteryPilotTheme(darkTheme = false) {
        HealthContent(previewHealthEstimate(), 248, 24500.0, 42.0, "5000", null, previewHealthCapabilities(), {}, {}, {})
    }
}

@Preview(showBackground = true, locale = "bn", name = "Health — Bengali")
@Composable
private fun HealthBengaliPreview() {
    BatteryPilotTheme(darkTheme = true, useBengaliTypography = true) {
        HealthContent(previewHealthEstimate(), 248, 24500.0, 42.0, "5000", null, previewHealthCapabilities(), {}, {}, {})
    }
}
