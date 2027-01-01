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
import com.batterypilot.app.presentation.components.CleanSectionCard
import com.batterypilot.app.presentation.components.MetricRowItem
import com.batterypilot.app.presentation.components.SecondaryTopBar
import com.batterypilot.app.presentation.theme.BatteryPilotTheme
import com.batterypilot.app.presentation.theme.BpDimens
import com.batterypilot.app.presentation.theme.LocalBpColors
import com.batterypilot.app.util.calculator.BatteryCalculators
import com.batterypilot.app.util.formatter.BatteryFormatters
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
        temperatureUnit = prefs.temperatureUnit,
        highTempAlertC = prefs.highTempAlertC,
        onBack = onBack
    )
}

@Composable
internal fun TemperatureContent(
    snapshot: BatterySnapshot,
    tempStats: TemperatureStats,
    temperatureUnit: TemperatureUnit,
    highTempAlertC: Float,
    onBack: () -> Unit
) {
    val bpColors = LocalBpColors.current
    val unitSymbol = if (temperatureUnit == TemperatureUnit.FAHRENHEIT) "°F" else "°C"
    val notAvailable = stringResource(R.string.label_not_available)
    val isWarning = (snapshot.temperatureC ?: 0f) >= highTempAlertC
    val ringVal = snapshot.temperatureC?.let {
        val v = if (temperatureUnit == TemperatureUnit.FAHRENHEIT) BatteryCalculators.celsiusToFahrenheit(it) else it
        String.format(Locale.US, "%.1f°", v)
    } ?: "N/A"
    val ringProgress = ((snapshot.temperatureC ?: 0f) / 50f).coerceIn(0f, 1f)

    val trendBars = remember(tempStats.history, temperatureUnit) {
        tempStats.history.takeLast(8).mapIndexed { idx, pt ->
            val v = if (temperatureUnit == TemperatureUnit.FAHRENHEIT) BatteryCalculators.celsiusToFahrenheit(pt.value.toFloat()) else pt.value.toFloat()
            BarDatum("${idx + 1}", v)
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
            title = "Temperature",
            subtitle = "Today",
            onBack = onBack
        )

        Spacer(modifier = Modifier.height(2.dp))
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            BatteryRing(
                progress = if (snapshot.temperatureC != null) ringProgress else 0f,
                primaryText = ringVal,
                secondaryText = "Current, $unitSymbol",
                isCharging = false,
                isWarning = isWarning,
                size = BpDimens.RingSize
            )
        }
        Spacer(modifier = Modifier.height(4.dp))

        // Exact 3-row card matching Temperature_fc62a309.png
        CleanSectionCard {
            MetricRowItem("Minimum", tempStats.minC?.let { BatteryFormatters.formatTemperature(it, temperatureUnit) } ?: notAvailable)
            MetricRowItem("Average", tempStats.avgC?.let { BatteryFormatters.formatTemperature(it, temperatureUnit) } ?: notAvailable)
            MetricRowItem("Maximum", tempStats.maxC?.let { BatteryFormatters.formatTemperature(it, temperatureUnit) } ?: notAvailable)
        }

        // Exact solid orange trend bar chart matching Temperature_fc62a309.png
        BarChartCard(
            title = "Temperature trend",
            data = trendBars,
            unitLabel = unitSymbol,
            barColor = bpColors.warningOrange
        )

        CleanSectionCard {
            Text(
                text = "Battery sensor temperature reflects the battery pack area only and does not represent internal CPU or motherboard temperature.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private fun sampleTempSnap() = BatterySnapshot(0, 1_735_400_000_000L, 78, BatteryChargeStatus.DISCHARGING, BatteryPlugType.NONE, 33.4f, 4120, -310.0, null, null, "Li-ion", true)
private fun sampleTempStats() = TemperatureStats(33.4f, 28.1f, 39.2f, 32.6f, 36.0f, 31.8f, listOf(29.0, 30.2, 31.5, 35.8, 39.2, 34.0, 32.6, 31.4).mapIndexed { i, v -> HistoryPoint(i.toLong(), v) })

@Preview(showBackground = true, name = "Temperature — Dark")
@Composable
private fun TempDarkPreview() { BatteryPilotTheme(darkTheme = true) { TemperatureContent(sampleTempSnap(), sampleTempStats(), TemperatureUnit.CELSIUS, 42f, {}) } }

@Preview(showBackground = true, name = "Temperature — Light")
@Composable
private fun TempLightPreview() { BatteryPilotTheme(darkTheme = false) { TemperatureContent(sampleTempSnap(), sampleTempStats(), TemperatureUnit.CELSIUS, 42f, {}) } }

@Preview(showBackground = true, locale = "bn", name = "Temperature — Bengali")
@Composable
private fun TempBengaliPreview() { BatteryPilotTheme(darkTheme = true, useBengaliTypography = true) { TemperatureContent(sampleTempSnap(), sampleTempStats(), TemperatureUnit.CELSIUS, 42f, {}) } }
