package com.batterypilot.app.presentation.overnight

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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.batterypilot.app.R
import com.batterypilot.app.di.AppContainer
import com.batterypilot.app.domain.model.OvernightDrainTest
import com.batterypilot.app.domain.model.UserPreferences
import com.batterypilot.app.presentation.components.BarChartCard
import com.batterypilot.app.presentation.components.BarDatum
import com.batterypilot.app.presentation.components.BatteryRing
import com.batterypilot.app.presentation.components.CleanSectionCard
import com.batterypilot.app.presentation.components.MetricRowItem
import com.batterypilot.app.presentation.components.PrimaryPillButton
import com.batterypilot.app.presentation.components.SecondaryTopBar
import com.batterypilot.app.presentation.components.StatTile
import com.batterypilot.app.presentation.components.StatTileRow
import com.batterypilot.app.presentation.theme.BatteryPilotTheme
import com.batterypilot.app.presentation.theme.BpDimens
import com.batterypilot.app.util.formatter.BatteryFormatters
import kotlinx.coroutines.launch
import java.util.Locale

@Composable
fun OvernightTestScreen(
    container: AppContainer,
    onBack: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val latestSnapshot by container.batteryEventMonitor.latestSnapshot.collectAsStateWithLifecycle()
    val prefs by container.preferencesRepository.preferences
        .collectAsStateWithLifecycle(initialValue = UserPreferences())
    val activeTest by container.batteryRepository.observeActiveOvernightTest()
        .collectAsStateWithLifecycle(initialValue = null)
    val overnightTests by container.batteryRepository.observeOvernightTests()
        .collectAsStateWithLifecycle(initialValue = emptyList())

    OvernightTestContent(
        currentLevelPercent = latestSnapshot.levelPercent,
        activeTest = activeTest,
        completedTests = overnightTests.filter { !it.isActive },
        onStartTest = {
            scope.launch {
                val snap = container.batteryManagerReader.readSnapshot(prefs = prefs)
                container.batteryRepository.startOvernightTest(snap)
            }
        },
        onStopTest = {
            scope.launch {
                val snap = container.batteryManagerReader.readSnapshot(prefs = prefs)
                container.batteryRepository.stopOvernightTest(snap)
            }
        },
        onBack = onBack
    )
}

@Composable
internal fun OvernightTestContent(
    currentLevelPercent: Int,
    activeTest: OvernightDrainTest?,
    completedTests: List<OvernightDrainTest>,
    onStartTest: () -> Unit,
    onStopTest: () -> Unit,
    onBack: () -> Unit
) {
    val latestCompleted = completedTests.firstOrNull()
    val comparisonBars = remember(completedTests) {
        completedTests
            .filter { it.avgDrainPerHour != null }
            .take(6)
            .reversed()
            .map { t ->
                BarDatum(
                    label = BatteryFormatters.formatTimestamp(t.startTimeMs, "d/M"),
                    value = (t.avgDrainPerHour ?: 0.0).toFloat()
                )
            }
    }

    val ringPrimary = when {
        activeTest != null -> "$currentLevelPercent%"
        latestCompleted?.avgDrainPerHour != null -> String.format(Locale.US, "%.2f", latestCompleted.avgDrainPerHour)
        else -> "$currentLevelPercent%"
    }
    val ringSecondary = when {
        activeTest != null -> "Recording active"
        latestCompleted?.avgDrainPerHour != null -> "%/hr last test"
        else -> "Ready to start"
    }
    val ringProgress = when {
        activeTest != null -> currentLevelPercent / 100f
        latestCompleted?.avgDrainPerHour != null -> ((latestCompleted.avgDrainPerHour ?: 0.0) / 5.0).toFloat().coerceIn(0f, 1f)
        else -> currentLevelPercent / 100f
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
            title = stringResource(R.string.overnight_title),
            subtitle = if (activeTest != null) "Monitoring standby loss" else "Measure standby & deep sleep",
            onBack = onBack
        )

        CleanSectionCard {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                BatteryRing(
                    progress = ringProgress,
                    primaryText = ringPrimary,
                    secondaryText = ringSecondary,
                    isWarning = (latestCompleted?.avgDrainPerHour ?: 0.0) > 2.0
                )
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = if (activeTest != null) {
                        "Leave the phone unused overnight, then tap below in the morning to record total drain and real Deep Sleep %."
                    } else {
                        "Start before sleeping and stop in the morning. Android background restrictions and sampling limits may affect overnight measurements."
                    },
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(14.dp))
                if (activeTest != null) {
                    PrimaryPillButton(
                        text = stringResource(R.string.action_stop_overnight_test),
                        onClick = onStopTest
                    )
                } else {
                    PrimaryPillButton(
                        text = stringResource(R.string.action_start_overnight_test),
                        onClick = onStartTest
                    )
                }
            }
        }

        val shownTest = activeTest ?: latestCompleted
        if (shownTest != null) {
            StatTileRow(
                left = { mod ->
                    StatTile(
                        label = "Start → Current/End",
                        value = "${shownTest.startLevelPercent}% → ${if (activeTest != null) currentLevelPercent else shownTest.endLevelPercent ?: "--"}%",
                        modifier = mod
                    )
                },
                right = { mod ->
                    StatTile(
                        label = "Duration",
                        value = BatteryFormatters.formatDuration(shownTest.durationMs),
                        modifier = mod
                    )
                }
            )
            StatTileRow(
                left = { mod ->
                    StatTile(
                        label = "Total Drain",
                        value = shownTest.totalDrainPercent?.let { "$it%" }
                            ?: stringResource(R.string.label_not_available),
                        modifier = mod
                    )
                },
                right = { mod ->
                    StatTile(
                        label = "Deep Sleep",
                        value = shownTest.deepSleepPercent?.let { String.format(Locale.US, "%.1f%%", it) }
                            ?: stringResource(R.string.label_not_available),
                        caption = "Kernel elapsed vs uptime",
                        modifier = mod
                    )
                }
            )
        }

        BarChartCard(
            title = "Previous Overnight Tests",
            subtitle = "Average %/hr",
            data = comparisonBars,
            unitLabel = "%/hr"
        )

        CleanSectionCard(
            title = "Test History",
            meta = "${completedTests.size} saved"
        ) {
            if (completedTests.isEmpty()) {
                Text(
                    text = "No completed overnight tests yet.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                completedTests.take(10).forEach { test ->
                    MetricRowItem(
                        label = "${BatteryFormatters.formatTimestamp(test.startTimeMs, "dd MMM")} · ${test.startLevelPercent}%→${test.endLevelPercent ?: "--"}% · ${BatteryFormatters.formatDuration(test.durationMs)}",
                        value = test.avgDrainPerHour?.let { String.format(Locale.US, "%.2f%%/hr", it) }
                            ?: stringResource(R.string.label_not_available)
                    )
                }
            }
        }
    }
}

private fun sampleOvernightHistory() = listOf(
    OvernightDrainTest(
        id = 1,
        startTimeMs = 1_735_380_000_000L,
        endTimeMs = 1_735_405_200_000L,
        startLevelPercent = 85,
        endLevelPercent = 79,
        startTempC = 30.0f,
        endTempC = 27.5f,
        deepSleepPercent = 89.2,
        isActive = false
    ),
    OvernightDrainTest(
        id = 2,
        startTimeMs = 1_735_290_000_000L,
        endTimeMs = 1_735_315_200_000L,
        startLevelPercent = 82,
        endLevelPercent = 74,
        startTempC = 31.2f,
        endTempC = 28.0f,
        deepSleepPercent = 84.5,
        isActive = false
    )
)

@Preview(showBackground = true, name = "Overnight Test — Dark")
@Composable
private fun OvernightDarkPreview() {
    BatteryPilotTheme(darkTheme = true) {
        OvernightTestContent(79, null, sampleOvernightHistory(), {}, {}, {})
    }
}

@Preview(showBackground = true, name = "Overnight Test — Light")
@Composable
private fun OvernightLightPreview() {
    BatteryPilotTheme(darkTheme = false) {
        OvernightTestContent(79, null, sampleOvernightHistory(), {}, {}, {})
    }
}

@Preview(showBackground = true, locale = "bn", name = "Overnight Test — Bengali")
@Composable
private fun OvernightBengaliPreview() {
    BatteryPilotTheme(darkTheme = true, useBengaliTypography = true) {
        OvernightTestContent(79, null, sampleOvernightHistory(), {}, {}, {})
    }
}
