package com.batterypilot.app.presentation.dashboard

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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.batterypilot.app.R
import com.batterypilot.app.di.AppContainer
import com.batterypilot.app.domain.model.BatteryChargeStatus
import com.batterypilot.app.domain.model.DataSourceTag
import com.batterypilot.app.domain.model.UserPreferences
import com.batterypilot.app.presentation.components.BatteryRingIndicator
import com.batterypilot.app.presentation.components.CleanSectionCard
import com.batterypilot.app.presentation.components.MetricRowItem
import com.batterypilot.app.util.formatter.BatteryFormatters

@Composable
fun DashboardScreen(
    container: AppContainer,
    onNavigateToHealth: () -> Unit,
    onNavigateToCharging: () -> Unit,
    onNavigateToDiagnosis: () -> Unit,
    onNavigateToStatistics: () -> Unit
) {
    val snapshot by container.batteryEventMonitor.latestSnapshot.collectAsStateWithLifecycle()
    val prefs by container.preferencesRepository.preferences
        .collectAsStateWithLifecycle(initialValue = UserPreferences())
    val sessions by container.batteryRepository.observeChargingSessions()
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val completedCapSessions by container.batteryRepository.observeCompletedCapacitySessions()
        .collectAsStateWithLifecycle(initialValue = emptyList())

    val detectedDesignMah = remember { container.batteryManagerReader.readSystemDesignCapacityMah() }
    val healthEstimate = remember(snapshot.levelPercent, prefs.manualDesignCapacityMah, completedCapSessions, snapshot.hardwareCycleCount) {
        container.calculateHealthUseCase(
            currentLevelPercent = snapshot.levelPercent,
            manualDesignCapacityMah = prefs.manualDesignCapacityMah,
            detectedDesignCapacityMah = detectedDesignMah,
            completedSessions = completedCapSessions,
            hardwareCycleCount = snapshot.hardwareCycleCount,
            replacementDateEpochMs = prefs.batteryReplacementDateMs
        )
    }
    val recentSession = sessions.firstOrNull()
    val statusText = when (snapshot.status) {
        BatteryChargeStatus.CHARGING -> stringResource(R.string.status_charging)
        BatteryChargeStatus.FULL -> stringResource(R.string.status_full)
        BatteryChargeStatus.DISCHARGING -> stringResource(R.string.status_discharging)
        BatteryChargeStatus.NOT_CHARGING -> stringResource(R.string.status_not_charging)
        BatteryChargeStatus.UNKNOWN -> stringResource(R.string.status_unknown)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onBackground)
                Text(stringResource(R.string.dashboard_subtitle), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            OutlinedButton(onClick = { container.batteryEventMonitor.refreshNow() }) {
                Text(stringResource(R.string.action_refresh))
            }
        }

        // Background monitoring reliability banner when optional service is off
        if (!prefs.backgroundServiceEnabled) {
            CleanSectionCard(title = "Background Alerts Off") {
                Text(
                    text = "On Android 8+, charging alerts and screen-on/off drain tracking may be unreliable while the optional background service is turned off. Enable it in Settings when needed.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Circular indicator with gentle liquid wave animation while charging
        CleanSectionCard {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                BatteryRingIndicator(
                    levelPercent = snapshot.levelPercent,
                    status = snapshot.status,
                    subtitle = statusText
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = listOf(
                        snapshot.temperatureC?.let { BatteryFormatters.formatTemperature(it, prefs.temperatureUnit) } ?: "Not available",
                        snapshot.voltageMv?.let { BatteryFormatters.formatVoltage(it) } ?: "Not available",
                        snapshot.chargingTechLabel ?: snapshot.plugType.name
                    ).joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        CleanSectionCard(title = stringResource(R.string.section_live_telemetry), meta = stringResource(R.string.source_measured)) {
            MetricRowItem(
                label = stringResource(R.string.label_temperature),
                value = snapshot.temperatureC?.let { BatteryFormatters.formatTemperature(it, prefs.temperatureUnit) } ?: "Not available",
                sourceTag = if (snapshot.temperatureC != null) DataSourceTag.MEASURED else DataSourceTag.UNAVAILABLE,
                animateValue = true
            )
            MetricRowItem(
                label = stringResource(R.string.label_voltage),
                value = snapshot.voltageMv?.let { BatteryFormatters.formatVoltage(it) } ?: "Not available",
                sourceTag = if (snapshot.voltageMv != null) DataSourceTag.MEASURED else DataSourceTag.UNAVAILABLE
            )
            MetricRowItem(
                label = stringResource(R.string.label_current),
                value = snapshot.currentMa?.let { BatteryFormatters.formatCurrentMa(it) } ?: "Not available",
                sourceTag = if (snapshot.currentMa != null) DataSourceTag.MEASURED else DataSourceTag.UNAVAILABLE,
                animateValue = true
            )
            MetricRowItem(
                label = stringResource(R.string.label_power),
                value = snapshot.powerWatts?.let { BatteryFormatters.formatPowerWatts(it) } ?: "Not available",
                sourceTag = if (snapshot.powerWatts != null) DataSourceTag.ESTIMATED else DataSourceTag.UNAVAILABLE
            )
            MetricRowItem(
                label = stringResource(R.string.label_technology),
                value = snapshot.technology ?: "Not available",
                sourceTag = if (snapshot.technology != null) DataSourceTag.MEASURED else DataSourceTag.UNAVAILABLE
            )
            MetricRowItem(
                label = stringResource(R.string.label_cycle_count_hw),
                value = snapshot.hardwareCycleCount?.toString() ?: "Not available",
                sourceTag = if (snapshot.hardwareCycleCount != null) DataSourceTag.MEASURED else DataSourceTag.UNAVAILABLE
            )
        }

        CleanSectionCard(
            title = stringResource(R.string.section_health_summary),
            meta = healthEstimate.confidence.name.replace("_", " ")
        ) {
            MetricRowItem(
                label = stringResource(R.string.label_health_estimate),
                value = healthEstimate.healthPercent?.let { BatteryFormatters.formatPercent(it) } ?: "Not available",
                sourceTag = healthEstimate.estimatedCapacitySource
            )
            MetricRowItem(
                label = stringResource(R.string.label_estimated_capacity),
                value = healthEstimate.estimatedFullCapacityMah?.let { BatteryFormatters.formatCapacityMah(it) } ?: "Not available",
                sourceTag = healthEstimate.estimatedCapacitySource
            )
            MetricRowItem(
                label = stringResource(R.string.label_design_capacity),
                value = healthEstimate.designCapacityMah?.let { BatteryFormatters.formatCapacityMah(it) } ?: "Not available",
                sourceTag = healthEstimate.designCapacitySource
            )
            Spacer(modifier = Modifier.height(8.dp))
            Button(onClick = onNavigateToHealth, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.action_open_health))
            }
        }

        CleanSectionCard(title = stringResource(R.string.section_recent_session), meta = if (recentSession?.isActive == true) "Active" else null) {
            if (recentSession == null) {
                Text(stringResource(R.string.empty_charging_sessions), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                MetricRowItem("${recentSession.startLevelPercent}% → ${recentSession.endLevelPercent}%", BatteryFormatters.formatDuration(recentSession.durationMs))
                MetricRowItem(stringResource(R.string.label_avg_power), recentSession.averagePowerWatts?.let { BatteryFormatters.formatPowerWatts(it) } ?: "Not available")
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onNavigateToCharging, modifier = Modifier.weight(1f)) { Text(stringResource(R.string.nav_charging)) }
            OutlinedButton(onClick = onNavigateToDiagnosis, modifier = Modifier.weight(1f)) { Text(stringResource(R.string.nav_diagnosis)) }
            OutlinedButton(onClick = onNavigateToStatistics, modifier = Modifier.weight(1f)) { Text(stringResource(R.string.nav_statistics)) }
        }
    }
}
