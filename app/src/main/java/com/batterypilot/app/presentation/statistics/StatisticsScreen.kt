package com.batterypilot.app.presentation.statistics

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.batterypilot.app.R
import com.batterypilot.app.di.AppContainer
import com.batterypilot.app.domain.model.HistoryPoint
import com.batterypilot.app.domain.model.TemperatureUnit
import com.batterypilot.app.domain.model.TimeRangeFilter
import com.batterypilot.app.domain.model.UserPreferences
import com.batterypilot.app.presentation.components.CleanSectionCard
import com.batterypilot.app.presentation.components.LightweightLineChart
import com.batterypilot.app.presentation.components.MetricRowItem
import com.batterypilot.app.util.calculator.BatteryCalculators
import com.batterypilot.app.util.formatter.BatteryFormatters

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StatisticsScreen(container: AppContainer) {
    var selectedFilter by remember { mutableStateOf(TimeRangeFilter.LAST_7_DAYS) }
    val sinceMs = remember(selectedFilter) {
        selectedFilter.days?.let { System.currentTimeMillis() - it.toLong() * 24 * 3_600_000L } ?: 0L
    }

    val prefs by container.preferencesRepository.preferences
        .collectAsStateWithLifecycle(initialValue = UserPreferences())
    val snapshots by container.batteryRepository.observeSnapshotsSince(sinceMs)
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val sessions by container.batteryRepository.observeChargingSessions()
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val overnightTests by container.batteryRepository.observeOvernightTests()
        .collectAsStateWithLifecycle(initialValue = emptyList())

    val filteredSessions = remember(sessions, sinceMs) { sessions.filter { it.startTimeMs >= sinceMs } }
    val drain = remember(snapshots, filteredSessions, overnightTests) {
        container.analyzeDrainUseCase(snapshots, filteredSessions, overnightTests)
    }
    val tempStats = remember(snapshots) { container.computeTemperatureStatsUseCase(snapshots) }

    val levelPoints = remember(snapshots) { snapshots.takeLast(60).map { HistoryPoint(it.timestampMs, it.levelPercent.toDouble()) } }
    val voltagePoints = remember(snapshots) { snapshots.filter { it.voltageMv != null }.takeLast(60).map { HistoryPoint(it.timestampMs, it.voltageMv!! / 1000.0) } }
    val tempPoints = remember(tempStats.history, prefs.temperatureUnit) {
        tempStats.history.map {
            val valConv = if (prefs.temperatureUnit == TemperatureUnit.FAHRENHEIT) {
                BatteryCalculators.celsiusToFahrenheit(it.value.toFloat()).toDouble()
            } else it.value
            it.copy(value = valConv)
        }
    }
    val tempUnitSymbol = if (prefs.temperatureUnit == TemperatureUnit.FAHRENHEIT) "°F" else "°C"

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(stringResource(R.string.statistics_title), style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onBackground)

        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            TimeRangeFilter.entries.forEach { filter ->
                val label = when (filter) {
                    TimeRangeFilter.TODAY -> "Today"
                    TimeRangeFilter.YESTERDAY -> "Yesterday"
                    TimeRangeFilter.LAST_7_DAYS -> "Last 7 Days"
                    TimeRangeFilter.LAST_30_DAYS -> "Last 30 Days"
                    TimeRangeFilter.ALL_TIME -> "All Time"
                }
                FilterChip(selected = selectedFilter == filter, onClick = { selectedFilter = filter }, label = { Text(label) })
            }
        }

        CleanSectionCard(title = stringResource(R.string.section_drain_analyzer), meta = "${snapshots.size} snapshots") {
            MetricRowItem("Hourly battery drain", drain.hourlyDrainPercent?.let { String.format("%.2f%%/hr", it) } ?: "Not available")
            MetricRowItem("Projected daily drain", drain.dailyDrainPercent?.let { String.format("%.1f%%/day", it) } ?: "Not available")
            MetricRowItem("Screen-on drain", drain.screenOnDrainPerHour?.let { String.format("%.2f%%/hr", it) } ?: "Not available")
            MetricRowItem("Screen-off / idle drain", drain.screenOffDrainPerHour?.let { String.format("%.2f%%/hr", it) } ?: "Not available")
            MetricRowItem("Overnight drain avg", drain.overnightDrainAvgPerHour?.let { String.format("%.2f%%/hr", it) } ?: "Not available")
            MetricRowItem("Average deep sleep", drain.avgDeepSleepPercent?.let { String.format("%.1f%%", it) } ?: "Not available")
            MetricRowItem("Avg discharge rate", drain.dischargeRateMa?.let { BatteryFormatters.formatCurrentMa(it) } ?: "Not available")
            MetricRowItem("Avg charging duration", BatteryFormatters.formatDuration(drain.avgChargingDurationMs))
            MetricRowItem("Tracked screen-on time", BatteryFormatters.formatDuration(drain.screenOnDurationMs))
            MetricRowItem("Tracked screen-off time", BatteryFormatters.formatDuration(drain.screenOffDurationMs))
        }

        CleanSectionCard(title = stringResource(R.string.section_temperature_monitor)) {
            MetricRowItem("Current temperature", tempStats.currentC?.let { BatteryFormatters.formatTemperature(it, prefs.temperatureUnit) } ?: "Not available")
            MetricRowItem("Min / Max", "${tempStats.minC?.let { BatteryFormatters.formatTemperature(it, prefs.temperatureUnit) } ?: "Not available"} / ${tempStats.maxC?.let { BatteryFormatters.formatTemperature(it, prefs.temperatureUnit) } ?: "Not available"}")
            MetricRowItem("Average temperature", tempStats.avgC?.let { BatteryFormatters.formatTemperature(it, prefs.temperatureUnit) } ?: "Not available")
            MetricRowItem("Charging avg", tempStats.avgChargingC?.let { BatteryFormatters.formatTemperature(it, prefs.temperatureUnit) } ?: "Not available")
            MetricRowItem("Discharging avg", tempStats.avgDischargingC?.let { BatteryFormatters.formatTemperature(it, prefs.temperatureUnit) } ?: "Not available")
            Text(
                text = "Note: Battery sensor temperature does not represent the entire device's internal CPU/motherboard temperature.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 6.dp)
            )
        }

        CleanSectionCard(title = "Battery Temperature Graph") { LightweightLineChart(points = tempPoints, unitLabel = tempUnitSymbol) }
        CleanSectionCard(title = "Battery Voltage Graph") { LightweightLineChart(points = voltagePoints, unitLabel = "V") }
        CleanSectionCard(title = "Battery Percentage Graph") { LightweightLineChart(points = levelPoints, unitLabel = "%") }
    }
}
