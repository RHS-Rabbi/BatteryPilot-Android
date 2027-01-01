package com.batterypilot.app.presentation.diagnosis

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.batterypilot.app.R
import com.batterypilot.app.di.AppContainer
import com.batterypilot.app.domain.model.AppScreenTimeEntry
import com.batterypilot.app.domain.model.AppScreenTimeResult
import com.batterypilot.app.domain.model.DiagnosisItem
import com.batterypilot.app.domain.model.DiagnosisSeverity
import com.batterypilot.app.domain.model.OvernightDrainTest
import com.batterypilot.app.domain.model.UserPreferences
import com.batterypilot.app.presentation.components.CleanSectionCard
import com.batterypilot.app.presentation.components.MetricRowItem
import com.batterypilot.app.presentation.components.PrimaryPillButton
import com.batterypilot.app.presentation.components.SecondaryPillButton
import com.batterypilot.app.presentation.components.SecondaryTopBar
import com.batterypilot.app.presentation.theme.BatteryPilotTheme
import com.batterypilot.app.presentation.theme.BpDimens
import com.batterypilot.app.util.formatter.BatteryFormatters
import kotlinx.coroutines.launch
import java.util.Locale

@Composable
fun DiagnosisScreen(
    container: AppContainer,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val latestSnapshot by container.batteryEventMonitor.latestSnapshot.collectAsStateWithLifecycle()
    val prefs by container.preferencesRepository.preferences
        .collectAsStateWithLifecycle(initialValue = UserPreferences())
    val snapshots by container.batteryRepository.observeSnapshotsSince(
        System.currentTimeMillis() - 7L * 24 * 3_600_000L
    ).collectAsStateWithLifecycle(initialValue = emptyList())
    val sessions by container.batteryRepository.observeChargingSessions()
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val completedCapSessions by container.batteryRepository.observeCompletedCapacitySessions()
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val activeTest by container.batteryRepository.observeActiveOvernightTest()
        .collectAsStateWithLifecycle(initialValue = null)
    val overnightTests by container.batteryRepository.observeOvernightTests()
        .collectAsStateWithLifecycle(initialValue = emptyList())

    val detectedDesignMah = remember { container.batteryManagerReader.readSystemDesignCapacityMah() }
    val health = remember(latestSnapshot.levelPercent, prefs.manualDesignCapacityMah, completedCapSessions) {
        container.calculateHealthUseCase(
            currentLevelPercent = latestSnapshot.levelPercent,
            manualDesignCapacityMah = prefs.manualDesignCapacityMah,
            detectedDesignCapacityMah = detectedDesignMah,
            completedSessions = completedCapSessions,
            hardwareCycleCount = latestSnapshot.hardwareCycleCount,
            replacementDateEpochMs = prefs.batteryReplacementDateMs
        )
    }
    val drain = remember(snapshots, sessions, overnightTests) {
        container.analyzeDrainUseCase(snapshots, sessions, overnightTests)
    }
    val tempStats = remember(snapshots) { container.computeTemperatureStatsUseCase(snapshots) }
    val findings = remember(latestSnapshot, health, drain, tempStats, sessions, prefs) {
        container.runDiagnosisUseCase(latestSnapshot, health, drain, tempStats, sessions, prefs)
    }
    val screenTimeResult = remember { container.appUsageReader.readScreenTimeLast24h() }

    DiagnosisContent(
        currentLevelPercent = latestSnapshot.levelPercent,
        activeTest = activeTest,
        overnightTests = overnightTests,
        findings = findings,
        screenTimeResult = screenTimeResult,
        onStartOvernightTest = {
            scope.launch {
                val snap = container.batteryManagerReader.readSnapshot(prefs = prefs)
                container.batteryRepository.startOvernightTest(snap)
            }
        },
        onStopOvernightTest = {
            scope.launch {
                val snap = container.batteryManagerReader.readSnapshot(prefs = prefs)
                container.batteryRepository.stopOvernightTest(snap)
            }
        },
        onOpenUsageAccess = { context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) },
        onBack = onBack
    )
}

@Composable
internal fun DiagnosisContent(
    currentLevelPercent: Int,
    activeTest: OvernightDrainTest?,
    overnightTests: List<OvernightDrainTest>,
    findings: List<DiagnosisItem>,
    screenTimeResult: AppScreenTimeResult,
    onStartOvernightTest: () -> Unit,
    onStopOvernightTest: () -> Unit,
    onOpenUsageAccess: () -> Unit,
    onBack: () -> Unit
) {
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
            title = stringResource(R.string.diagnosis_title),
            subtitle = "Battery advice & standby checks",
            onBack = onBack
        )

        CleanSectionCard(
            title = stringResource(R.string.section_overnight_test),
            meta = if (activeTest != null) "Running" else "Idle"
        ) {
            if (activeTest != null) {
                MetricRowItem("Started at", BatteryFormatters.formatTimestamp(activeTest.startTimeMs, "dd MMM HH:mm"))
                MetricRowItem("Starting battery", "${activeTest.startLevelPercent}%")
                MetricRowItem("Current battery", "$currentLevelPercent%")
                MetricRowItem("Elapsed duration", BatteryFormatters.formatDuration(activeTest.durationMs))
                Spacer(modifier = Modifier.height(10.dp))
                PrimaryPillButton(
                    text = stringResource(R.string.action_stop_overnight_test),
                    onClick = onStopOvernightTest
                )
            } else {
                Text(
                    text = "Start before sleeping, leave the phone unused, and stop in the morning to measure total drain, average %/hr, and real Deep Sleep percentage.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(10.dp))
                PrimaryPillButton(
                    text = stringResource(R.string.action_start_overnight_test),
                    onClick = onStartOvernightTest
                )
            }

            val completed = overnightTests.filter { !it.isActive }
            if (completed.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                completed.take(5).forEach { test ->
                    MetricRowItem(
                        label = "${test.startLevelPercent}% → ${test.endLevelPercent ?: "--"}% · ${BatteryFormatters.formatDuration(test.durationMs)} · Deep Sleep ${test.deepSleepPercent?.let { String.format(Locale.US, "%.1f%%", it) } ?: stringResource(R.string.label_not_available)}",
                        value = "${test.totalDrainPercent ?: "--"}% (${test.avgDrainPerHour?.let { String.format(Locale.US, "%.2f%%/hr", it) } ?: "N/A"})"
                    )
                }
            }
        }

        CleanSectionCard(title = stringResource(R.string.section_diagnosis_findings)) {
            if (findings.isEmpty()) {
                Text(
                    text = "No unusual issues detected from current local readings.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                findings.forEachIndexed { idx, item ->
                    if (idx > 0) {
                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 8.dp),
                            color = MaterialTheme.colorScheme.outline
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            text = "[${item.severity.name}] ${item.summary}",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = item.recommendation,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Basis: ${item.basis}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f)
                        )
                    }
                }
            }
        }

        // Optional Screen-Time view ONLY (never per-app battery usage)
        CleanSectionCard(title = "Screen Time (Optional · Last 24h)") {
            when (screenTimeResult) {
                is AppScreenTimeResult.PermissionRequired -> {
                    Text(
                        text = screenTimeResult.explanation,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    SecondaryPillButton(
                        text = "Open Usage Access Settings",
                        onClick = onOpenUsageAccess
                    )
                }
                is AppScreenTimeResult.Unavailable -> {
                    Text(
                        text = screenTimeResult.reason,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                is AppScreenTimeResult.Available -> {
                    Text(
                        text = screenTimeResult.notice,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                    screenTimeResult.entries.take(10).forEach { entry ->
                        MetricRowItem(
                            label = entry.appLabel,
                            value = BatteryFormatters.formatDuration(entry.foregroundTimeMs)
                        )
                    }
                }
            }
        }
    }
}

private fun sampleFindings() = listOf(
    DiagnosisItem(
        id = "temp",
        severity = DiagnosisSeverity.WARNING,
        titleResKey = "temp",
        summary = "Warm charging observed",
        recommendation = "Avoid heavy gaming while charging and allow airflow around the device.",
        basis = "Preview sample"
    ),
    DiagnosisItem(
        id = "sleep",
        severity = DiagnosisSeverity.INFO,
        titleResKey = "sleep",
        summary = "Healthy standby efficiency",
        recommendation = "Overnight drain stays below 1%/hr with strong deep sleep.",
        basis = "Preview sample"
    )
)

private fun sampleScreenTime() = AppScreenTimeResult.Available(
    entries = listOf(
        AppScreenTimeEntry("com.example.a", "Sample Browser", 72 * 60_000L),
        AppScreenTimeEntry("com.example.b", "Sample Chat", 45 * 60_000L)
    ),
    notice = "Screen foreground time only — no per-app battery usage."
)

@Preview(showBackground = true, name = "Diagnosis — Dark")
@Composable
private fun DiagnosisDarkPreview() {
    BatteryPilotTheme(darkTheme = true) {
        DiagnosisContent(79, null, emptyList(), sampleFindings(), sampleScreenTime(), {}, {}, {}, {})
    }
}

@Preview(showBackground = true, name = "Diagnosis — Light")
@Composable
private fun DiagnosisLightPreview() {
    BatteryPilotTheme(darkTheme = false) {
        DiagnosisContent(79, null, emptyList(), sampleFindings(), sampleScreenTime(), {}, {}, {}, {})
    }
}

@Preview(showBackground = true, locale = "bn", name = "Diagnosis — Bengali")
@Composable
private fun DiagnosisBengaliPreview() {
    BatteryPilotTheme(darkTheme = true, useBengaliTypography = true) {
        DiagnosisContent(79, null, emptyList(), sampleFindings(), sampleScreenTime(), {}, {}, {}, {})
    }
}
