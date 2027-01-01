package com.batterypilot.app.presentation.overnight

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.batterypilot.app.presentation.components.BatteryRing
import com.batterypilot.app.presentation.components.CleanSectionCard
import com.batterypilot.app.presentation.components.MetricRowItem
import com.batterypilot.app.presentation.components.PrimaryPillButton
import com.batterypilot.app.presentation.components.SecondaryTopBar
import com.batterypilot.app.presentation.theme.BatteryPilotTheme
import com.batterypilot.app.presentation.theme.BpDimens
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
    val latest = completedTests.firstOrNull()
    val previous = completedTests.getOrNull(1)
    val notAvailable = stringResource(R.string.label_not_available)

    val ringPrimary = when {
        activeTest != null -> "$currentLevelPercent%"
        latest?.totalDrainPercent != null -> "${latest.totalDrainPercent}%"
        else -> "$currentLevelPercent%"
    }
    val ringSecondary = when {
        activeTest != null -> "Recording"
        latest != null -> "used in ${(latest.durationMs / 3_600_000L).coerceAtLeast(1L)} h"
        else -> "Ready"
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = BpDimens.ScreenHorizontalPadding, vertical = 14.dp)
            ) {
                if (activeTest != null) {
                    PrimaryPillButton(text = "Stop test", onClick = onStopTest)
                } else {
                    PrimaryPillButton(text = "Start new test", onClick = onStartTest)
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(
                    horizontal = BpDimens.ScreenHorizontalPadding,
                    vertical = BpDimens.ScreenVerticalPadding
                ),
            verticalArrangement = Arrangement.spacedBy(BpDimens.SectionSpacing)
        ) {
            SecondaryTopBar(
                title = "Overnight test",
                subtitle = if (activeTest != null) "Monitoring active" else if (latest != null) "Latest result" else "Standby drain check",
                onBack = onBack
            )

            Spacer(modifier = Modifier.height(2.dp))
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                BatteryRing(
                    progress = 1f,
                    primaryText = ringPrimary,
                    secondaryText = ringSecondary,
                    size = BpDimens.RingSize
                )
            }
            Spacer(modifier = Modifier.height(4.dp))

            val shown = activeTest ?: latest
            CleanSectionCard(title = "Result") {
                if (shown == null) {
                    Text(
                        text = "No overnight test recorded yet. Start before sleeping and stop in the morning.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    MetricRowItem("Start", "${shown.startLevelPercent}%")
                    MetricRowItem(
                        "End",
                        if (activeTest != null) "$currentLevelPercent%" else shown.endLevelPercent?.let { "$it%" } ?: notAvailable
                    )
                    MetricRowItem(
                        "Average",
                        shown.avgDrainPerHour?.let { String.format(Locale.US, "%.2f%%/h", it) } ?: notAvailable
                    )
                    MetricRowItem(
                        "Previous test",
                        previous?.avgDrainPerHour?.let { String.format(Locale.US, "%.2f%%/h", it) } ?: notAvailable
                    )
                    if (shown.deepSleepPercent != null) {
                        MetricRowItem("Deep sleep", String.format(Locale.US, "%.1f%%", shown.deepSleepPercent))
                    }
                }
            }

            CleanSectionCard {
                Text(
                    text = "Android background limits may affect accuracy.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

private fun sampleOvernight() = listOf(
    OvernightDrainTest(1, 1_735_380_000_000L, 1_735_405_200_000L, 85, 79, 30f, 27.5f, deepSleepPercent = 89.2, isActive = false),
    OvernightDrainTest(2, 1_735_290_000_000L, 1_735_315_200_000L, 82, 74, 31f, 28f, deepSleepPercent = 84.5, isActive = false)
)

@Preview(showBackground = true, name = "Overnight — Dark")
@Composable
private fun OvernightDarkPreview() { BatteryPilotTheme(darkTheme = true) { OvernightTestContent(79, null, sampleOvernight(), {}, {}, {}) } }

@Preview(showBackground = true, name = "Overnight — Light")
@Composable
private fun OvernightLightPreview() { BatteryPilotTheme(darkTheme = false) { OvernightTestContent(79, null, sampleOvernight(), {}, {}, {}) } }

@Preview(showBackground = true, locale = "bn", name = "Overnight — Bengali")
@Composable
private fun OvernightBengaliPreview() { BatteryPilotTheme(darkTheme = true, useBengaliTypography = true) { OvernightTestContent(79, null, sampleOvernight(), {}, {}, {}) } }
