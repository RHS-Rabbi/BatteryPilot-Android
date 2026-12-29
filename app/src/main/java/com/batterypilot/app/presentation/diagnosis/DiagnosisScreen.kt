package com.batterypilot.app.presentation.diagnosis

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.batterypilot.app.R
import com.batterypilot.app.di.AppContainer
import com.batterypilot.app.domain.model.AppScreenTimeResult
import com.batterypilot.app.domain.model.UserPreferences
import com.batterypilot.app.presentation.components.CleanSectionCard
import com.batterypilot.app.presentation.components.MetricRowItem
import com.batterypilot.app.util.formatter.BatteryFormatters
import kotlinx.coroutines.launch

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

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(stringResource(R.string.diagnosis_title), style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onBackground)
            OutlinedButton(onClick = onBack) { Text("Back") }
        }

        // Overnight Drain Test with Deep Sleep %
        CleanSectionCard(title = stringResource(R.string.section_overnight_test), meta = if (activeTest != null) "Running" else "Idle") {
            if (activeTest != null) {
                MetricRowItem("Started at", BatteryFormatters.formatTimestamp(activeTest!!.startTimeMs, "dd MMM HH:mm"))
                MetricRowItem("Starting battery", "${activeTest!!.startLevelPercent}%")
                MetricRowItem("Current battery", "${latestSnapshot.levelPercent}%")
                MetricRowItem("Elapsed duration", BatteryFormatters.formatDuration(activeTest!!.durationMs))
                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    onClick = {
                        scope.launch {
                            val snap = container.batteryManagerReader.readSnapshot(prefs = prefs)
                            container.batteryRepository.stopOvernightTest(snap)
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text(stringResource(R.string.action_stop_overnight_test)) }
            } else {
                Text(
                    text = "Start before sleeping, leave the phone unused, and stop in the morning to measure total drain, average %/hr, and real Deep Sleep percentage (via kernel elapsedRealtime vs uptime).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    onClick = {
                        scope.launch {
                            val snap = container.batteryManagerReader.readSnapshot(prefs = prefs)
                            container.batteryRepository.startOvernightTest(snap)
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text(stringResource(R.string.action_start_overnight_test)) }
            }

            val completed = overnightTests.filter { !it.isActive }
            if (completed.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                completed.take(5).forEach { test ->
                    MetricRowItem(
                        label = "${test.startLevelPercent}% → ${test.endLevelPercent ?: "--"}% · ${BatteryFormatters.formatDuration(test.durationMs)} · Deep Sleep ${test.deepSleepPercent?.let { String.format("%.1f%%", it) } ?: "Not available"}",
                        value = "${test.totalDrainPercent ?: "--"}% (${test.avgDrainPerHour?.let { String.format("%.2f%%/hr", it) } ?: "N/A"})"
                    )
                }
            }
        }

        CleanSectionCard(title = stringResource(R.string.section_diagnosis_findings)) {
            findings.forEach { item ->
                Column(modifier = Modifier.padding(vertical = 6.dp)) {
                    Text("[${item.severity.name}] ${item.summary}", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold), color = MaterialTheme.colorScheme.onSurface)
                    Text(item.recommendation, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 2.dp))
                    Text("Basis: ${item.basis}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f))
                }
            }
        }

        // Section 10 replacement: Optional Screen-Time view ONLY (no per-app battery usage)
        CleanSectionCard(title = "Screen Time (Optional · Last 24h)") {
            when (screenTimeResult) {
                is AppScreenTimeResult.PermissionRequired -> {
                    Text(screenTimeResult.explanation, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = { context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Open Usage Access Settings") }
                }
                is AppScreenTimeResult.Unavailable -> {
                    Text(screenTimeResult.reason, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                is AppScreenTimeResult.Available -> {
                    Text(
                        text = screenTimeResult.notice,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                    screenTimeResult.entries.take(10).forEach { entry ->
                        MetricRowItem(label = entry.appLabel, value = BatteryFormatters.formatDuration(entry.foregroundTimeMs))
                    }
                }
            }
        }
    }
}
