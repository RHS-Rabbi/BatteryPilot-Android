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
        capacityInput = capacityInput,
        replacementDateMs = prefs.batteryReplacementDateMs,
        capabilities = capabilities,
        onCapacityInputChange = { capacityInput = it.filter { ch -> ch.isDigit() } },
        onSaveDesignCapacity = {
            val parsed = capacityInput.toIntOrNull() ?: 0
            scope.launch { container.preferencesRepository.setDesignCapacityMah(parsed) }
        },
        onMarkReplaced = {
            scope.launch { container.preferencesRepository.setBatteryReplacementDate(System.currentTimeMillis()) }
        }
    )
}

@Composable
internal fun HealthContent(
    health: BatteryHealthEstimate,
    hardwareCycleCount: Int?,
    cumulativeChargedPct: Double,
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
    val confidenceLabel = health.confidence.name.replace("_", " ").lowercase().replaceFirstChar { it.uppercase() }
    val notAvailable = stringResource(R.string.label_not_available)

    val cycleTileLabel = if (hardwareCycleCount != null) "Cycles (OS)" else "Cycles (est.)"
    val cycleTileValue = hardwareCycleCount?.toString()
        ?: if (equivalentCycles > 0.0) String.format(Locale.US, "%.0f", equivalentCycles) else notAvailable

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
            title = "Health",
            subtitle = "$confidenceLabel confidence"
        )

        Spacer(modifier = Modifier.height(2.dp))
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            BatteryRing(
                progress = ((health.healthPercent ?: 0.0) / 100.0).toFloat(),
                primaryText = health.healthPercent?.let { BatteryFormatters.formatPercent(it, 0) } ?: "N/A",
                secondaryText = "Estimated health",
                isCharging = false,
                isWarning = (health.healthPercent ?: 100.0) < 80.0,
                size = BpDimens.RingSize
            )
        }
        Spacer(modifier = Modifier.height(4.dp))

        StatTileRow(
            left = { mod ->
                StatTile(
                    label = "Full charge (est.)",
                    value = health.estimatedFullCapacityMah?.takeIf { it > 0.0 }?.let { BatteryFormatters.formatCapacityMah(it) } ?: notAvailable,
                    modifier = mod
                )
            },
            right = { mod ->
                StatTile(
                    label = "Design (${health.designCapacitySource.name.lowercase()})",
                    value = health.designCapacityMah?.takeIf { it > 0.0 }?.let { BatteryFormatters.formatCapacityMah(it) } ?: notAvailable,
                    modifier = mod
                )
            }
        )

        StatTileRow(
            left = { mod ->
                StatTile(
                    label = cycleTileLabel,
                    value = cycleTileValue,
                    modifier = mod
                )
            },
            right = { mod ->
                StatTile(
                    label = "Sessions used",
                    value = "${health.validSessionCount}",
                    modifier = mod
                )
            }
        )

        BarChartCard(
            title = "Capacity trend, 6 months",
            data = sixMonthBars,
            unitLabel = "mAh"
        )

        // Below-fold design capacity editor & replacement tracker
        CleanSectionCard(title = stringResource(R.string.section_design_capacity_config)) {
            OutlinedTextField(
                value = capacityInput,
                onValueChange = onCapacityInputChange,
                label = { Text("Design capacity (mAh)") },
                placeholder = { Text("e.g. 4000") },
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
                    text = "Mark replaced",
                    onClick = onMarkReplaced,
                    modifier = Modifier.weight(1f)
                )
            }
            if (replacementDateMs != null) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Replaced: ${BatteryFormatters.formatTimestamp(replacementDateMs, "dd MMM yyyy")}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        CleanSectionCard {
            Text(
                text = "Formula: Health (%) = (Estimated Full Charge ÷ Design Capacity) × 100. Hardware cycle count is only exposed on Android 14+ when supported by firmware.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (capabilities.notes.isNotEmpty()) {
            CleanSectionCard(title = "Device notes (${capabilities.model})") {
                capabilities.notes.forEach { note ->
                    Text(
                        text = "• $note",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 2.dp)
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
            BarDatum(fmt.format(Date(items.first().timestampMs)), items.map { it.value }.average().toFloat())
        }
}

private fun previewHealthEstimate(): BatteryHealthEstimate {
    val now = 1_735_400_000_000L
    val monthMs = 30L * 24 * 3_600_000L
    return BatteryHealthEstimate(
        designCapacityMah = 4000.0, designCapacitySource = DataSourceTag.MANUAL,
        estimatedFullCapacityMah = 3640.0, estimatedCapacitySource = DataSourceTag.ESTIMATED,
        healthPercent = 91.0, remainingCapacityMah = 2839.0, confidence = ConfidenceLevel.MEDIUM,
        validSessionCount = 14, totalAnalyzedDeltaPercent = 640, degradationPercent = 9.0,
        capacityHistoryPoints = listOf(
            HistoryPoint(now - 5 * monthMs, 3800.0), HistoryPoint(now - 4 * monthMs, 3770.0),
            HistoryPoint(now - 3 * monthMs, 3740.0), HistoryPoint(now - 2 * monthMs, 3700.0),
            HistoryPoint(now - 1 * monthMs, 3670.0), HistoryPoint(now, 3640.0)
        ),
        hardwareCycleCount = null, replacementDateEpochMs = null
    )
}

private fun previewCaps() = DeviceCapabilities("Preview Device", "Sample OEM", "14", 34, true, true, true, true, false, emptyList())

@Preview(showBackground = true, name = "Health — Dark")
@Composable
private fun HealthDarkPreview() {
    BatteryPilotTheme(darkTheme = true) {
        HealthContent(previewHealthEstimate(), null, 21200.0, "4000", null, previewCaps(), {}, {}, {})
    }
}

@Preview(showBackground = true, name = "Health — Light")
@Composable
private fun HealthLightPreview() {
    BatteryPilotTheme(darkTheme = false) {
        HealthContent(previewHealthEstimate(), null, 21200.0, "4000", null, previewCaps(), {}, {}, {})
    }
}

@Preview(showBackground = true, locale = "bn", name = "Health — Bengali")
@Composable
private fun HealthBengaliPreview() {
    BatteryPilotTheme(darkTheme = true, useBengaliTypography = true) {
        HealthContent(previewHealthEstimate(), null, 21200.0, "4000", null, previewCaps(), {}, {}, {})
    }
}
