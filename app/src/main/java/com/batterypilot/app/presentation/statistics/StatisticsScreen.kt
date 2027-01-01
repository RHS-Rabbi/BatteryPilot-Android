package com.batterypilot.app.presentation.statistics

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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import com.batterypilot.app.domain.model.DrainAnalysis
import com.batterypilot.app.domain.model.HistoryPoint
import com.batterypilot.app.domain.model.OvernightDrainTest
import com.batterypilot.app.domain.model.TemperatureStats
import com.batterypilot.app.domain.model.TemperatureUnit
import com.batterypilot.app.domain.model.TimeRangeFilter
import com.batterypilot.app.domain.model.UserPreferences
import com.batterypilot.app.presentation.components.BarChartCard
import com.batterypilot.app.presentation.components.BarDatum
import com.batterypilot.app.presentation.components.ChartCard
import com.batterypilot.app.presentation.components.CleanSectionCard
import com.batterypilot.app.presentation.components.LightweightLineChart
import com.batterypilot.app.presentation.components.MetricRowItem
import com.batterypilot.app.presentation.components.PageHeader
import com.batterypilot.app.presentation.components.PrimaryPillButton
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
fun StatisticsScreen(
    container: AppContainer,
    onNavigateToReport: () -> Unit = {}
) {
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

    StatisticsContent(
        selectedFilter = selectedFilter,
        onSelectFilter = { selectedFilter = it },
        temperatureUnit = prefs.temperatureUnit,
        snapshots = snapshots,
        drain = drain,
        tempStats = tempStats,
        latestOvernightTest = overnightTests.firstOrNull { !it.isActive },
        onNavigateToReport = onNavigateToReport
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun StatisticsContent(
    selectedFilter: TimeRangeFilter,
    onSelectFilter: (TimeRangeFilter) -> Unit,
    temperatureUnit: TemperatureUnit,
    snapshots: List<BatterySnapshot>,
    drain: DrainAnalysis,
    tempStats: TemperatureStats,
    latestOvernightTest: OvernightDrainTest?,
    onNavigateToReport: () -> Unit
) {
    val bpColors = LocalBpColors.current
    val notAvailable = stringResource(R.string.label_not_available)
    val dailyUsageBars = remember(snapshots) { computeDailyUsageBars(snapshots) }
    val maxTempBars = remember(snapshots, temperatureUnit) { computeDailyMaxTempBars(snapshots, temperatureUnit) }

    val levelPoints = remember(snapshots) { snapshots.takeLast(60).map { HistoryPoint(it.timestampMs, it.levelPercent.toDouble()) } }
    val voltagePoints = remember(snapshots) { snapshots.filter { it.voltageMv != null }.takeLast(60).map { HistoryPoint(it.timestampMs, it.voltageMv!! / 1000.0) } }
    val tempPoints = remember(tempStats.history, temperatureUnit) {
        tempStats.history.map {
            val valConv = if (temperatureUnit == TemperatureUnit.FAHRENHEIT) {
                BatteryCalculators.celsiusToFahrenheit(it.value.toFloat()).toDouble()
            } else it.value
            it.copy(value = valConv)
        }
    }
    val tempUnitSymbol = if (temperatureUnit == TemperatureUnit.FAHRENHEIT) "°F" else "°C"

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
            title = stringResource(R.string.statistics_title),
            subtitle = "${snapshots.size} recorded snapshots"
        )

        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            TimeRangeFilter.entries.forEach { filter ->
                val label = when (filter) {
                    TimeRangeFilter.TODAY -> "Today"
                    TimeRangeFilter.YESTERDAY -> "Yesterday"
                    TimeRangeFilter.LAST_7_DAYS -> "7 Days"
                    TimeRangeFilter.LAST_30_DAYS -> "30 Days"
                    TimeRangeFilter.ALL_TIME -> "All"
                }
                FilterChip(
                    selected = selectedFilter == filter,
                    onClick = { onSelectFilter(filter) },
                    label = { Text(label) },
                    modifier = Modifier.heightIn(min = BpDimens.MinTouchTarget)
                )
            }
        }

        BarChartCard(
            title = "Daily Battery Usage",
            subtitle = "Total % drained",
            data = dailyUsageBars,
            unitLabel = "%"
        )

        BarChartCard(
            title = "Daily Max Temperature",
            subtitle = "Peak sensor reading",
            data = maxTempBars,
            unitLabel = tempUnitSymbol,
            barColor = bpColors.warningOrange
        )

        StatTileRow(
            left = { mod ->
                StatTile(
                    label = "Screen-On Drain",
                    value = drain.screenOnDrainPerHour?.let { String.format(Locale.US, "%.1f%%/hr", it) } ?: notAvailable,
                    caption = "Active display",
                    modifier = mod
                )
            },
            right = { mod ->
                StatTile(
                    label = "Screen-Off Drain",
                    value = drain.screenOffDrainPerHour?.let { String.format(Locale.US, "%.2f%%/hr", it) } ?: notAvailable,
                    caption = "Standby / idle",
                    modifier = mod
                )
            }
        )

        StatTileRow(
            left = { mod ->
                StatTile(
                    label = "Deep Sleep",
                    value = drain.avgDeepSleepPercent?.let { String.format(Locale.US, "%.1f%%", it) } ?: notAvailable,
                    caption = "Overnight avg",
                    modifier = mod
                )
            },
            right = { mod ->
                StatTile(
                    label = "Screen Time",
                    value = if (drain.screenOnDurationMs > 0L) BatteryFormatters.formatDuration(drain.screenOnDurationMs) else notAvailable,
                    caption = "Tracked period",
                    modifier = mod
                )
            }
        )

        // Direct link from Stats -> Battery Report
        PrimaryPillButton(
            text = stringResource(R.string.action_open_report),
            onClick = onNavigateToReport
        )

        CleanSectionCard(
            title = stringResource(R.string.section_overnight_test),
            meta = if (latestOvernightTest != null) "Latest result" else "No completed test"
        ) {
            if (latestOvernightTest == null) {
                Text(
                    text = "Run an Overnight Drain Test from Home to measure standby loss and deep sleep percentage.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                MetricRowItem(
                    label = "Level Change",
                    value = "${latestOvernightTest.startLevelPercent}% → ${latestOvernightTest.endLevelPercent?.let { "$it%" } ?: notAvailable}"
                )
                MetricRowItem(
                    label = "Duration",
                    value = BatteryFormatters.formatDuration(latestOvernightTest.durationMs)
                )
                MetricRowItem(
                    label = "Total Drain",
                    value = latestOvernightTest.totalDrainPercent?.let { "$it%" } ?: notAvailable
                )
                MetricRowItem(
                    label = "Average Drain Rate",
                    value = latestOvernightTest.avgDrainPerHour?.let { String.format(Locale.US, "%.2f%%/hr", it) } ?: notAvailable
                )
                MetricRowItem(
                    label = "Deep Sleep",
                    value = latestOvernightTest.deepSleepPercent?.let { String.format(Locale.US, "%.1f%%", it) } ?: notAvailable
                )
            }
        }

        CleanSectionCard(title = stringResource(R.string.section_drain_analyzer)) {
            MetricRowItem("Hourly battery drain", drain.hourlyDrainPercent?.let { String.format(Locale.US, "%.2f%%/hr", it) } ?: notAvailable)
            MetricRowItem("Projected daily drain", drain.dailyDrainPercent?.let { String.format(Locale.US, "%.1f%%/day", it) } ?: notAvailable)
            MetricRowItem("Overnight drain avg", drain.overnightDrainAvgPerHour?.let { String.format(Locale.US, "%.2f%%/hr", it) } ?: notAvailable)
            MetricRowItem("Avg discharge rate", drain.dischargeRateMa?.let { BatteryFormatters.formatCurrentMa(it) } ?: notAvailable)
            MetricRowItem("Avg charging duration", BatteryFormatters.formatDuration(drain.avgChargingDurationMs))
            MetricRowItem("Tracked screen-off time", BatteryFormatters.formatDuration(drain.screenOffDurationMs))
        }

        CleanSectionCard(title = stringResource(R.string.section_temperature_monitor)) {
            MetricRowItem("Current temperature", tempStats.currentC?.let { BatteryFormatters.formatTemperature(it, temperatureUnit) } ?: notAvailable)
            MetricRowItem("Min / Max", "${tempStats.minC?.let { BatteryFormatters.formatTemperature(it, temperatureUnit) } ?: notAvailable} / ${tempStats.maxC?.let { BatteryFormatters.formatTemperature(it, temperatureUnit) } ?: notAvailable}")
            MetricRowItem("Average temperature", tempStats.avgC?.let { BatteryFormatters.formatTemperature(it, temperatureUnit) } ?: notAvailable)
            MetricRowItem("Charging avg", tempStats.avgChargingC?.let { BatteryFormatters.formatTemperature(it, temperatureUnit) } ?: notAvailable)
            MetricRowItem("Discharging avg", tempStats.avgDischargingC?.let { BatteryFormatters.formatTemperature(it, temperatureUnit) } ?: notAvailable)
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Note: Battery sensor temperature does not represent the entire device's internal CPU/motherboard temperature.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        ChartCard(title = "Battery Temperature Graph", subtitle = tempUnitSymbol) {
            LightweightLineChart(points = tempPoints, unitLabel = tempUnitSymbol, lineColor = bpColors.warningOrange)
        }
        ChartCard(title = "Battery Voltage Graph", subtitle = "V") {
            LightweightLineChart(points = voltagePoints, unitLabel = "V")
        }
        ChartCard(title = "Battery Percentage Graph", subtitle = "%") {
            LightweightLineChart(points = levelPoints, unitLabel = "%")
        }
    }
}

private fun computeDailyUsageBars(snapshots: List<BatterySnapshot>): List<BarDatum> {
    if (snapshots.size < 2) return emptyList()
    val dayKey = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    val dayLabel = SimpleDateFormat("EEE", Locale.US)
    return snapshots
        .groupBy { dayKey.format(Date(it.timestampMs)) }
        .toSortedMap()
        .entries
        .toList()
        .takeLast(7)
        .map { (_, items) ->
            val ordered = items.sortedBy { it.timestampMs }
            var drained = 0f
            for (i in 1 until ordered.size) {
                val diff = ordered[i - 1].levelPercent - ordered[i].levelPercent
                if (diff > 0) drained += diff
            }
            BarDatum(label = dayLabel.format(Date(ordered.first().timestampMs)), value = drained)
        }
}

private fun computeDailyMaxTempBars(snapshots: List<BatterySnapshot>, unit: TemperatureUnit): List<BarDatum> {
    val withTemp = snapshots.filter { it.temperatureC != null }
    if (withTemp.isEmpty()) return emptyList()
    val dayKey = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    val dayLabel = SimpleDateFormat("EEE", Locale.US)
    return withTemp
        .groupBy { dayKey.format(Date(it.timestampMs)) }
        .toSortedMap()
        .entries
        .toList()
        .takeLast(7)
        .map { (_, items) ->
            val maxC = items.mapNotNull { it.temperatureC }.maxOrNull() ?: 0f
            val converted = if (unit == TemperatureUnit.FAHRENHEIT) {
                BatteryCalculators.celsiusToFahrenheit(maxC)
            } else maxC
            BarDatum(label = dayLabel.format(Date(items.first().timestampMs)), value = converted)
        }
}

private fun previewStatsBundle(): Triple<List<BatterySnapshot>, DrainAnalysis, TemperatureStats> {
    val day = 86_400_000L
    val base = 1_735_400_000_000L
    val snaps = (0..4).flatMap { d ->
        listOf(
            BatterySnapshot(0, base - (4 - d) * day, 90, BatteryChargeStatus.DISCHARGING, BatteryPlugType.NONE, 31f + d, 4150, -320.0, null, null, "Li-ion", true),
            BatterySnapshot(0, base - (4 - d) * day + 3_600_000L * 8, 52 - d * 2, BatteryChargeStatus.DISCHARGING, BatteryPlugType.NONE, 34f + d, 3890, -280.0, null, null, "Li-ion", false)
        )
    }
    val drain = DrainAnalysis(3.2, 76.8, 8.4, 0.72, 0.65, 0.86, 88.4, -310.0, 4L * 3_600_000L + 12L * 60_000L, 11L * 3_600_000L, 52L * 60_000L, 14L * 3_600_000L)
    val tempStats = TemperatureStats(33.4f, 28.0f, 39.2f, 33.0f, 35.8f, 31.6f, listOf(HistoryPoint(base - 4 * day, 31.0), HistoryPoint(base - 3 * day, 33.5), HistoryPoint(base - 2 * day, 35.2), HistoryPoint(base - 1 * day, 32.8), HistoryPoint(base, 33.4)))
    return Triple(snaps, drain, tempStats)
}

private fun previewOvernightResult() = OvernightDrainTest(
    startTimeMs = 1_735_400_000_000L - 7L * 3_600_000L,
    endTimeMs = 1_735_400_000_000L,
    startLevelPercent = 85,
    endLevelPercent = 79,
    startTempC = 30.0f,
    endTempC = 27.5f,
    deepSleepPercent = 89.2,
    isActive = false
)

@Preview(showBackground = true, name = "Stats — Dark")
@Composable
private fun StatsDarkPreview() {
    val (snaps, drain, tempStats) = previewStatsBundle()
    BatteryPilotTheme(darkTheme = true) {
        StatisticsContent(TimeRangeFilter.LAST_7_DAYS, {}, TemperatureUnit.CELSIUS, snaps, drain, tempStats, previewOvernightResult(), {})
    }
}

@Preview(showBackground = true, name = "Stats — Light")
@Composable
private fun StatsLightPreview() {
    val (snaps, drain, tempStats) = previewStatsBundle()
    BatteryPilotTheme(darkTheme = false) {
        StatisticsContent(TimeRangeFilter.LAST_7_DAYS, {}, TemperatureUnit.CELSIUS, snaps, drain, tempStats, previewOvernightResult(), {})
    }
}

@Preview(showBackground = true, locale = "bn", name = "Stats — Bengali")
@Composable
private fun StatsBengaliPreview() {
    val (snaps, drain, tempStats) = previewStatsBundle()
    BatteryPilotTheme(darkTheme = true, useBengaliTypography = true) {
        StatisticsContent(TimeRangeFilter.LAST_7_DAYS, {}, TemperatureUnit.CELSIUS, snaps, drain, tempStats, previewOvernightResult(), {})
    }
}
