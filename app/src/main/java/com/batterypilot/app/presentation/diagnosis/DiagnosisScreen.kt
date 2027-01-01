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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.batterypilot.app.di.AppContainer
import com.batterypilot.app.domain.model.AppScreenTimeEntry
import com.batterypilot.app.domain.model.AppScreenTimeResult
import com.batterypilot.app.domain.model.DiagnosisItem
import com.batterypilot.app.domain.model.DiagnosisSeverity
import com.batterypilot.app.domain.model.UserPreferences
import com.batterypilot.app.presentation.components.CleanSectionCard
import com.batterypilot.app.presentation.components.MetricRowItem
import com.batterypilot.app.presentation.components.SecondaryPillButton
import com.batterypilot.app.presentation.components.SecondaryTopBar
import com.batterypilot.app.presentation.theme.BatteryPilotTheme
import com.batterypilot.app.presentation.theme.BpDimens
import com.batterypilot.app.util.formatter.BatteryFormatters

@Composable
fun DiagnosisScreen(
    container: AppContainer,
    onBack: () -> Unit
) {
    val context = LocalContext.current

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
        findings = findings,
        screenTimeResult = screenTimeResult,
        onOpenUsageAccess = { context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) },
        onBack = onBack
    )
}

@Composable
internal fun DiagnosisContent(
    findings: List<DiagnosisItem>,
    screenTimeResult: AppScreenTimeResult,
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
            title = "Diagnosis",
            subtitle = "Rule-based insights",
            onBack = onBack
        )

        // Exact stacked minimalist insight cards matching Diagnosis_7d14f2f9.png
        if (findings.isEmpty()) {
            CleanSectionCard(title = "Status") {
                Text(
                    text = "Keep monitoring over more sessions to generate insights.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        } else {
            findings.forEach { item ->
                CleanSectionCard(title = item.summary) {
                    Text(
                        text = item.recommendation,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        // Exact disclaimer card matching Diagnosis_7d14f2f9.png
        CleanSectionCard {
            Text(
                text = "These are estimates, not a hardware diagnosis.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
        }

        // Optional Screen-Time view (below fold, never per-app battery usage)
        CleanSectionCard(title = "Screen time (optional · 24h)") {
            when (screenTimeResult) {
                is AppScreenTimeResult.PermissionRequired -> {
                    Text(
                        text = screenTimeResult.explanation,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    SecondaryPillButton(text = "Open Usage Access Settings", onClick = onOpenUsageAccess)
                }
                is AppScreenTimeResult.Unavailable -> {
                    Text(
                        text = screenTimeResult.reason,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                is AppScreenTimeResult.Available -> {
                    screenTimeResult.entries.take(8).forEach { entry ->
                        MetricRowItem(entry.appLabel, BatteryFormatters.formatDuration(entry.foregroundTimeMs))
                    }
                }
            }
        }
    }
}

private fun sampleDx() = listOf(
    DiagnosisItem("temp", DiagnosisSeverity.WARNING, "temp", "High temperature while charging", "Stop heavy use and let the phone cool", "Sensor"),
    DiagnosisItem("drain", DiagnosisSeverity.INFO, "drain", "Overnight drain is normal", "0.86% per hour", "Test"),
    DiagnosisItem("cap", DiagnosisSeverity.INFO, "cap", "Estimated capacity: 91%", "Keep monitoring over more sessions", "Sessions")
)

private fun sampleSt() = AppScreenTimeResult.Available(listOf(AppScreenTimeEntry("a", "Browser", 72 * 60_000L)), "Screen time only.")

@Preview(showBackground = true, name = "Diagnosis — Dark")
@Composable
private fun DxDarkPreview() { BatteryPilotTheme(darkTheme = true) { DiagnosisContent(sampleDx(), sampleSt(), {}, {}) } }

@Preview(showBackground = true, name = "Diagnosis — Light")
@Composable
private fun DxLightPreview() { BatteryPilotTheme(darkTheme = false) { DiagnosisContent(sampleDx(), sampleSt(), {}, {}) } }

@Preview(showBackground = true, locale = "bn", name = "Diagnosis — Bengali")
@Composable
private fun DxBengaliPreview() { BatteryPilotTheme(darkTheme = true, useBengaliTypography = true) { DiagnosisContent(sampleDx(), sampleSt(), {}, {}) } }
