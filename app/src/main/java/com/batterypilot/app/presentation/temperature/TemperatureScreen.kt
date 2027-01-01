package com.batterypilot.app.presentation.temperature

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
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
import com.batterypilot.app.domain.model.HistoryPoint
import com.batterypilot.app.domain.model.TemperatureStats
import com.batterypilot.app.domain.model.TemperatureUnit
import com.batterypilot.app.domain.model.UserPreferences
import com.batterypilot.app.presentation.components.BarChartCard
import com.batterypilot.app.presentation.components.BarDatum
import com.batterypilot.app.presentation.components.BatteryRing
import com.batterypilot.app.presentation.components.ChartCard
import com.batterypilot.app.presentation.components.CleanSectionCard
import com.batterypilot.app.presentation.components.LightweightLineChart
import com.batterypilot.app.presentation.components.MetricRowItem
import com.batterypilot.app.presentation.components.SecondaryTopBar
import com.batterypilot.app.presentation.components.StatTile
import com.batterypilot.app.presentation.components.StatTileRow
import com.batterypilot.app.presentation.theme.BatteryPilotTheme
import com.batterypilot.app.presentation.theme.BpDimens
import com.batterypilot.app.presentation.theme.LocalBpColors
import com.batterypilot.app.util.calculator.BatteryCalculators
import com.batterypilot.app.util.formatter.BatteryFormatters
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun TemperatureScreen(
    container: AppContainer,
    onBack: () -> Unit
) {
    val snapshot by container.batteryEventMonitor.latestSnapshot.collectAsStateWithLifecycle()
    val prefs by container.preferencesRepository.preferences
        .collectAsStateWithLifecycle(initialValue = UserPreferences())
    val snapshots by container.batteryRepository.observeSnapshotsSince(
        System.currentTimeMillis() - 7L * 24 * 3_600_000L
    ).collectAsStateWithLifecycle(initialValue = emptyList())
    val tempStats = remember(snapshots) { container.computeTemperatureStatsUseCase(snapshots) }

    TemperatureContent(
        snapshot = snapshot,
        tempStats = tempStats,
        snapshots = snapshots,
        temperatureUnit = prefs.temperatureUnit,
        highTempAlertC = prefs.highTempAlertC,
        onBack = onBack
    )
}

@Composable
internal fun TemperatureContent(
    snapshot: BatterySnapshot,
    tempStats: TemperatureStats,
    snapshots: List<BatterySnapshot>,
    temperatureUnit: TemperatureUnit,
    highTempAlertC: Float,
    onBack: () -> Unit
) {
    val bpColors = LocalBpColors.current
    val unitSymbol = if (temperatureUnit == TemperatureUnit.FAHRENHEIT) "°F" else "°C"
    val isWarning = (snapshot.temperatureC ?: 0f) >= highTempAlertC
    val currentDisplay = snapshot.temperatureC?.let {
        BatteryFormatters.formatTemperature(it, temperatureUnit)
    } ?: stringResource(R.string.label_not_available)

    val ringProgress = ((snapshot.temperatureC ?: 0f) / 55f).coerceIn(0f, 1f)
    val convertedHistory = remember(tempStats.history, temperatureUnit) {
        tempStats.history.map { pt ->
            val v = if (temperatureUnit == TemperatureUnit.FAHRENHEIT) {
                BatteryCalculators.celsiusToFahrenheit(pt.value.toFloat()).toDouble()
            } else pt.value
            pt.copy(value = v)
        }
    }
    val dailyMaxBars = remember(snapshots, temperatureUnit) {
        val withTemp = snapshots.filter { it.temperatureC != null }
        if (withTemp.isEmpty()) emptyList()
        else {
            val dayKey = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            val dayLabel = SimpleDateFormat("EEE", Locale.US)
            withTemp.groupBy { dayKey.format(Date(it.timestampMs)) }
                .toSortedMap()
                .entries
                .toList()
                .takeLast(7)
                .map { (_, items) ->
                    val maxC = items.mapNotNull { it.temperatureC }.maxOrNull() ?: 0f
                    val v = if (temperatureUnit == TemperatureUnit.FAHRENHEIT) {
                        BatteryCalculators.celsiusToFahrenheit(maxC)
                    } else maxC
                    BarDatum(dayLabel.format(Date(items.first().timestampMs)), v)
                }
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
        SecondaryTopBar(
            title = stringResource(R.string.temperature_title),
            subtitle = if (isWarning) "Elevated temperature detected" else "Battery sensor reading",
            onBack = onBack
        )

        CleanSectionCard {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                BatteryRing(
                    progress = ringProgress,
                    primaryText = currentDisplay,
                    secondaryText = if (isWarning) "Above limit" else "Normal range",
                    isCharging = snapshot.status == BatteryChargeStatus.CHARGING,
                    isWarning = isWarning
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Alert threshold: ${BatteryFormatters.formatTemperature(highTempAlertC, temperatureUnit)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        StatTileRow(
            left = { mod ->
                StatTile(
                    label = "Minimum",
                    value = tempStats.minC?.let { BatteryFormatters.formatTemperature(it, temperatureUnit) }
                        ?: stringResource(R.string.label_not_available),
                    caption = "Last 7 days",
                    modifier = mod
                )
            },
            right = { mod ->
                StatTile(
                    label = "Maximum",
                    value = tempStats.maxC?.let { BatteryFormatters.formatTemperature(it, temperatureUnit) }
                        ?: stringResource(R.string.label_not_available),
                    caption = "Last 7 days",
                    isWarning = (tempStats.maxC ?: 0f) >= highTempAlertC,
                    modifier = mod
                )
            }
        )

        StatTileRow(
            left = { mod ->
                StatTile(
                    label = "Charging Avg",
                    value = tempStats.avgChargingC?.let { BatteryFormatters.formatTemperature(it, temperatureUnit) }
                        ?: stringResource(R.string.label_not_available),
                    modifier = mod
                )
            },
            right = { mod ->
                StatTile(
                    label = "Discharging Avg",
                    value = tempStats.avgDischargingC?.let { BatteryFormatters.formatTemperature(it, temperatureUnit) }
                        ?: stringResource(R.string.label_not_available),
                    modifier = mod
                )
            }
        )

        BarChartCard(
            title = "Daily Peak Temperature",
            subtitle = "7-day max",
            data = dailyMaxBars,
            unitLabel = unitSymbol,
            barColor = bpColors.warningOrange
        )

        ChartCard(title = "Temperature Trend", subtitle = unitSymbol) {
            LightweightLineChart(
                points = convertedHistory,
                unitLabel = unitSymbol,
                lineColor = bpColors.warningOrange
            )
        }

        CleanSectionCard(title = "Sensor Notes") {
            MetricRowItem(
                label = "Average (7 days)",
                value = tempStats.avgC?.let { BatteryFormatters.formatTemperature(it, temperatureUnit) }
                    ?: stringResource(R.string.label_not_available)
            )
            MetricRowItem(
                label = "Current Voltage",
                value = snapshot.voltageMv?.let { BatteryFormatters.formatVoltage(it) }
                    ?: stringResource(R.string.label_not_available)
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Battery sensor temperature reflects the battery pack area only and does not represent internal CPU or motherboard temperature.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private fun sampleTempSnapshot() = BatterySnapshot(
    timestampMs = 1_735_400_000_000L,
    levelPercent = 74,
    status = BatteryChargeStatus.DISCHARGING,
    plugType = BatteryPlugType.NONE,
    temperatureC = 34.2f,
    voltageMv = 4080,
    currentMa = -310.0,
    chargeCounterMah = null,
    powerWatts = null,
    technology = "Li-ion",
    isScreenOn = true
)

private fun sampleTempStats() = TemperatureStats(
    currentC = 34.2f,
    minC = 27.5f,
    maxC = 41.0f,
    avgC = 33.4f,
    avgChargingC = 36.8f,
    avgDischargingC = 31.8f,
    history = listOf(
        HistoryPoint(1_735_300_000_000L, 29.0),
        HistoryPoint(1_735_320_000_000L, 33.2),
        HistoryPoint(1_735_340_000_000L, 38.4),
        HistoryPoint(1_735_360_000_000L, 34.2)
    )
)

@Preview(showBackground = true, name = "Temperature — Dark")
@Composable
private fun TemperatureDarkPreview() {
    BatteryPilotTheme(darkTheme = true) {
        TemperatureContent(sampleTempSnapshot(), sampleTempStats(), listOf(sampleTempSnapshot()), TemperatureUnit.CELSIUS, 40f, {})
    }
}

@Preview(showBackground = true, name = "Temperature — Light")
@Composable
private fun TemperatureLightPreview() {
    BatteryPilotTheme(darkTheme = false) {
        TemperatureContent(sampleTempSnapshot(), sampleTempStats(), listOf(sampleTempSnapshot()), TemperatureUnit.CELSIUS, 40f, {})
    }
}

@Preview(showBackground = true, locale = "bn", name = "Temperature — Bengali")
@Composable
private fun TemperatureBengaliPreview() {
    BatteryPilotTheme(darkTheme = true, useBengaliTypography = true) {
        TemperatureContent(sampleTempSnapshot(), sampleTempStats(), listOf(sampleTempSnapshot()), TemperatureUnit.CELSIUS, 40f, {})
    }
}
