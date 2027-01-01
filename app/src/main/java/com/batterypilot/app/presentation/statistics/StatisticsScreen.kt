package com.batterypilot.app.presentation.statistics

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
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

    val rangeLabel = when (selectedFilter) {
        TimeRangeFilter.TODAY -> "Today"
        TimeRangeFilter.YESTERDAY -> "Yesterday"
        TimeRangeFilter.LAST_7_DAYS -> "Last 7 days"
        TimeRangeFilter.LAST_30_DAYS -> "Last 30 days"
        TimeRangeFilter.ALL_TIME -> "All time"
    }

    val levelPoints = remember(snapshots) { snapshots.takeLast(60).map { HistoryPoint(it.timestampMs, it.levelPercent.toDouble()) } }
    val voltagePoints = remember(snapshots) { snapshots.filter { it.voltageMv != null }.takeLast(60).map { HistoryPoint(it.timestampMs, it.voltageMv!! / 1000.0) } }
    val tempPoints = remember(tempStats.history, temperatureUnit) {
        tempStats.history.map {
            val v = if (temperatureUnit == TemperatureUnit.FAHRENHEIT) BatteryCalculators.celsiusToFahrenheit(it.value.toFloat()).toDouble() else it.value
            it.copy(value = v)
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
            title = "Statistics",
            subtitle = rangeLabel
        )

        BarChartCard(
            title = "Daily usage",
            data = dailyUsageBars,
            unitLabel = "%"
        )

        BarChartCard(
            title = "Max temperature",
            data = maxTempBars,
            unitLabel = tempUnitSymbol,
            barColor = bpColors.warningOrange
        )

        StatTileRow(
            left = { mod ->
                StatTile(
                    label = "Screen-on drain",
                    value = drain.screenOnDrainPerHour?.let { String.format(Locale.US, "%.1f%%/h", it) } ?: notAvailable,
                    modifier = mod
                )
            },
            right = { mod ->
                StatTile(
                    label = "Screen-off drain",
                    value = drain.screenOffDrainPerHour?.let { String.format(Locale.US, "%.1f%%/h", it) } ?: notAvailable,
                    modifier = mod
                )
            }
        )

        StatTileRow(
            left = { mod ->
                StatTile(
                    label = "Deep sleep",
                    value = drain.avgDeepSleepPercent?.let { String.format(Locale.US, "%.0f%%", it) } ?: notAvailable,
                    modifier = mod
                )
            },
            right = { mod ->
                StatTile(
                    label = "Screen time/day",
                    value = if (drain.screenOnDurationMs > 0L) BatteryFormatters.formatDuration(drain.screenOnDurationMs) else notAvailable,
                    modifier = mod
                )
            }
        )

        // Exact "Overnight test" card matching Statistics_ba738a32.png
        CleanSectionCard(title = "Overnight test") {
            if (latestOvernightTest == null) {
                Text(
                    text = "No completed test yet",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                val hours = (latestOvernightTest.durationMs / 3_600_000L).coerceAtLeast(1L)
                MetricRowItem(
                    label = "${latestOvernightTest.startLevelPercent}% to ${latestOvernightTest.endLevelPercent ?: "--"}%, $hours h",
                    value = latestOvernightTest.avgDrainPerHour?.let { String.format(Locale.US, "%.2f%%/h", it) } ?: notAvailable
                )
            }
        }

        // Below-fold report link, range filters & detailed graphs
        PrimaryPillButton(
            text = stringResource(R.string.action_open_report),
            onClick = onNavigateToReport
        )

        CleanSectionCard(title = "Time range") {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TimeRangeFilter.entries.forEach { filter ->
                    val label = when (filter) {
                        TimeRangeFilter.TODAY -> "Today"
                        TimeRangeFilter.YESTERDAY -> "Yesterday"
                        TimeRangeFilter.LAST_7_DAYS -> "7d"
                        TimeRangeFilter.LAST_30_DAYS -> "30d"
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
        }

        ChartCard(title = "Temperature history", subtitle = tempUnitSymbol) {
            LightweightLineChart(points = tempPoints, unitLabel = tempUnitSymbol, lineColor = bpColors.warningOrange)
        }
        ChartCard(title = "Voltage history", subtitle = "V") {
            LightweightLineChart(points = voltagePoints, unitLabel = "V")
        }
        ChartCard(title = "Battery level", subtitle = "%") {
            LightweightLineChart(points = levelPoints, unitLabel = "%")
        }
    }
}

private fun computeDailyUsageBars(snapshots: List<BatterySnapshot>): List<BarDatum> {
    if (snapshots.size < 2) return emptyList()
    val dayKey = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    val dayLabel = SimpleDateFormat("EEE", Locale.US)
    return snapshots.groupBy { dayKey.format(Date(it.timestampMs)) }.toSortedMap().entries.toList().takeLast(7).map { (_, items) ->
        val ordered = items.sortedBy { it.timestampMs }
        var drained = 0f
        for (i in 1 until ordered.size) {
            val diff = ordered[i - 1].levelPercent - ordered[i].levelPercent
            if (diff > 0) drained += diff
        }
        BarDatum(dayLabel.format(Date(ordered.first().timestampMs)), drained)
    }
}

private fun computeDailyMaxTempBars(snapshots: List<BatterySnapshot>, unit: TemperatureUnit): List<BarDatum> {
    val withTemp = snapshots.filter { it.temperatureC != null }
    if (withTemp.isEmpty()) return emptyList()
    val dayKey = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    val dayLabel = SimpleDateFormat("EEE", Locale.US)
    return withTemp.groupBy { dayKey.format(Date(it.timestampMs)) }.toSortedMap().entries.toList().takeLast(7).map { (_, items) ->
        val maxC = items.mapNotNull { it.temperatureC }.maxOrNull() ?: 0f
        val v = if (unit == TemperatureUnit.FAHRENHEIT) BatteryCalculators.celsiusToFahrenheit(maxC) else maxC
        BarDatum(dayLabel.format(Date(items.first().timestampMs)), v)
    }
}

private fun previewStatsData(): Triple<List<BatterySnapshot>, DrainAnalysis, TemperatureStats> {
    val day = 86_400_000L
    val base = 1_735_400_000_000L
    val snaps = listOf(48, 72, 34, 62, 78, 44, 38).mapIndexed { i, drop ->
        listOf(
            BatterySnapshot(0, base - (6 - i) * day, 95, BatteryChargeStatus.DISCHARGING, BatteryPlugType.NONE, 33f + (i % 4), 4120, -320.0, null, null, "Li-ion", true),
            BatterySnapshot(0, base - (6 - i) * day + 28_800_000L, 95 - drop, BatteryChargeStatus.DISCHARGING, BatteryPlugType.NONE, 35f + (i % 4), 3890, -280.0, null, null, "Li-ion", false)
        )
    }.flatten()
    val drain = DrainAnalysis(3.2, 76.8, 11.2, 0.9, 0.8, 0.86, 84.0, -310.0, 4L * 3_600_000L + 5L * 60_000L, 11L * 3_600_000L, 52L * 60_000L, 14L * 3_600_000L)
    val tempStats = TemperatureStats(33.4f, 28.1f, 39.2f, 32.6f, 35.8f, 31.6f, listOf(HistoryPoint(base - 4 * day, 31.0), HistoryPoint(base - 3 * day, 33.5), HistoryPoint(base - 2 * day, 35.2), HistoryPoint(base - 1 * day, 32.8), HistoryPoint(base, 33.4)))
    return Triple(snaps, drain, tempStats)
}

private fun previewOvernight() = OvernightDrainTest(0, 1_735_400_000_000L - 7L * 3_600_000L, 1_735_400_000_000L, 85, 79, 30f, 27.5f, deepSleepPercent = 84.0, isActive = false)

@Preview(showBackground = true, name = "Stats — Dark")
@Composable
private fun StatsDarkPreview() {
    val (s, d, t) = previewStatsData()
    BatteryPilotTheme(darkTheme = true) { StatisticsContent(TimeRangeFilter.LAST_7_DAYS, {}, TemperatureUnit.CELSIUS, s, d, t, previewOvernight(), {}) }
}

@Preview(showBackground = true, name = "Stats — Light")
@Composable
private fun StatsLightPreview() {
    val (s, d, t) = previewStatsData()
    BatteryPilotTheme(darkTheme = false) { StatisticsContent(TimeRangeFilter.LAST_7_DAYS, {}, TemperatureUnit.CELSIUS, s, d, t, previewOvernight(), {}) }
}

@Preview(showBackground = true, locale = "bn", name = "Stats — Bengali")
@Composable
private fun StatsBengaliPreview() {
    val (s, d, t) = previewStatsData()
    BatteryPilotTheme(darkTheme = true, useBengaliTypography = true) { StatisticsContent(TimeRangeFilter.LAST_7_DAYS, {}, TemperatureUnit.CELSIUS, s, d, t, previewOvernight(), {}) }
}
