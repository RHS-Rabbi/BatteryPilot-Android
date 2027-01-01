package com.batterypilot.app.presentation.dashboard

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
import com.batterypilot.app.domain.model.BatteryHealthEstimate
import com.batterypilot.app.domain.model.BatteryPlugType
import com.batterypilot.app.domain.model.BatterySnapshot
import com.batterypilot.app.domain.model.ChargeSpeedCategory
import com.batterypilot.app.domain.model.ChargingSession
import com.batterypilot.app.domain.model.ConfidenceLevel
import com.batterypilot.app.domain.model.DataSourceTag
import com.batterypilot.app.domain.model.TemperatureUnit
import com.batterypilot.app.domain.model.UserPreferences
import com.batterypilot.app.presentation.components.BatteryRing
import com.batterypilot.app.presentation.components.CleanSectionCard
import com.batterypilot.app.presentation.components.MetricRowItem
import com.batterypilot.app.presentation.components.MobileInfoCard
import com.batterypilot.app.presentation.components.PageHeader
import com.batterypilot.app.presentation.components.SettingRow
import com.batterypilot.app.presentation.components.StatTile
import com.batterypilot.app.presentation.components.StatTileRow
import com.batterypilot.app.presentation.theme.BatteryPilotTheme
import com.batterypilot.app.presentation.theme.BpDimens
import com.batterypilot.app.presentation.theme.LocalBpColors
import com.batterypilot.app.service.battery.MobileInfo
import com.batterypilot.app.util.formatter.BatteryFormatters
import java.util.Calendar

@Composable
fun DashboardScreen(
    container: AppContainer,
    onNavigateToHealth: () -> Unit,
    onNavigateToCharging: () -> Unit,
    onNavigateToTemperature: () -> Unit,
    onNavigateToOvernight: () -> Unit,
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

    val startOfDayMs = remember {
        Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }
    val todaySnapshots by container.batteryRepository.observeSnapshotsSince(startOfDayMs)
        .collectAsStateWithLifecycle(initialValue = emptyList())

    val detectedDesignMah = remember { container.batteryManagerReader.readSystemDesignCapacityMah() }
    val mobileInfo = remember { container.deviceInfoReader.read() }
    val healthEstimate = remember(
        snapshot.levelPercent,
        prefs.manualDesignCapacityMah,
        completedCapSessions,
        snapshot.hardwareCycleCount,
        prefs.batteryReplacementDateMs
    ) {
        container.calculateHealthUseCase(
            currentLevelPercent = snapshot.levelPercent,
            manualDesignCapacityMah = prefs.manualDesignCapacityMah,
            detectedDesignCapacityMah = detectedDesignMah,
            completedSessions = completedCapSessions,
            hardwareCycleCount = snapshot.hardwareCycleCount,
            replacementDateEpochMs = prefs.batteryReplacementDateMs
        )
    }

    val todaySessions = remember(sessions, startOfDayMs) {
        sessions.filter { it.startTimeMs >= startOfDayMs }
    }
    val todayDrain = remember(todaySnapshots, todaySessions) {
        container.analyzeDrainUseCase(todaySnapshots, todaySessions, emptyList())
    }
    val todayUsedPercent = remember(todaySnapshots) {
        computeTodayUsedPercent(todaySnapshots)
    }

    val statusText = when (snapshot.status) {
        BatteryChargeStatus.CHARGING -> stringResource(R.string.status_charging)
        BatteryChargeStatus.FULL -> stringResource(R.string.status_full)
        BatteryChargeStatus.DISCHARGING -> stringResource(R.string.status_discharging)
        BatteryChargeStatus.NOT_CHARGING -> stringResource(R.string.status_not_charging)
        BatteryChargeStatus.UNKNOWN -> stringResource(R.string.status_unknown)
    }

    val subtitle = snapshot.chargingTechLabel
        ?.takeIf { it.isNotBlank() }
        ?: if (prefs.backgroundServiceEnabled) "Live monitoring on" else "Live device data"

    DashboardContent(
        subtitle = subtitle,
        snapshot = snapshot,
        statusText = statusText,
        temperatureUnit = prefs.temperatureUnit,
        backgroundServiceEnabled = prefs.backgroundServiceEnabled,
        healthEstimate = healthEstimate,
        todayUsedPercent = todayUsedPercent,
        todayScreenOnMs = todayDrain.screenOnDurationMs,
        recentSession = sessions.firstOrNull(),
        mobileInfo = mobileInfo,
        onNavigateToHealth = onNavigateToHealth,
        onNavigateToCharging = onNavigateToCharging,
        onNavigateToTemperature = onNavigateToTemperature,
        onNavigateToOvernight = onNavigateToOvernight,
        onNavigateToDiagnosis = onNavigateToDiagnosis,
        onNavigateToStatistics = onNavigateToStatistics
    )
}

@Composable
internal fun DashboardContent(
    subtitle: String,
    snapshot: BatterySnapshot,
    statusText: String,
    temperatureUnit: TemperatureUnit,
    backgroundServiceEnabled: Boolean,
    healthEstimate: BatteryHealthEstimate,
    todayUsedPercent: Int?,
    todayScreenOnMs: Long,
    recentSession: ChargingSession?,
    mobileInfo: MobileInfo,
    onNavigateToHealth: () -> Unit,
    onNavigateToCharging: () -> Unit,
    onNavigateToTemperature: () -> Unit,
    onNavigateToOvernight: () -> Unit,
    onNavigateToDiagnosis: () -> Unit,
    onNavigateToStatistics: () -> Unit
) {
    val bpColors = LocalBpColors.current
    val isCharging = snapshot.status == BatteryChargeStatus.CHARGING
    val notAvailable = stringResource(R.string.label_not_available)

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
            title = stringResource(R.string.app_name),
            subtitle = subtitle
        )

        // Centered 190dp ring directly on the background (matches Main / HomeLight / HomeBangla)
        Spacer(modifier = Modifier.height(2.dp))
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            BatteryRing(
                progress = snapshot.levelPercent / 100f,
                primaryText = "${snapshot.levelPercent}%",
                secondaryText = statusText,
                isCharging = isCharging,
                isWarning = false,
                size = BpDimens.RingSize
            )
        }
        Spacer(modifier = Modifier.height(4.dp))

        // Exact 2-column StatTile grid (green Health, orange Temperature)
        StatTileRow(
            left = { mod ->
                StatTile(
                    label = "Health (est.)",
                    value = healthEstimate.healthPercent?.let { BatteryFormatters.formatPercent(it, 0) } ?: notAvailable,
                    valueColor = if (healthEstimate.healthPercent != null) bpColors.accentGreen else null,
                    onClick = onNavigateToHealth,
                    modifier = mod
                )
            },
            right = { mod ->
                StatTile(
                    label = "Temperature",
                    value = snapshot.temperatureC?.let { BatteryFormatters.formatTemperature(it, temperatureUnit) } ?: notAvailable,
                    valueColor = if (snapshot.temperatureC != null) bpColors.warningOrange else null,
                    animateValue = true,
                    onClick = onNavigateToTemperature,
                    modifier = mod
                )
            }
        )

        StatTileRow(
            left = { mod ->
                StatTile(
                    label = "Voltage",
                    value = snapshot.voltageMv?.let { BatteryFormatters.formatVoltage(it) } ?: notAvailable,
                    modifier = mod
                )
            },
            right = { mod ->
                StatTile(
                    label = "Current",
                    value = snapshot.currentMa?.let { BatteryFormatters.formatCurrentMa(it) } ?: notAvailable,
                    animateValue = true,
                    onClick = onNavigateToCharging,
                    modifier = mod
                )
            }
        )

        StatTileRow(
            left = { mod ->
                StatTile(
                    label = "Capacity (est.)",
                    value = healthEstimate.estimatedFullCapacityMah
                        ?.takeIf { it > 0.0 }
                        ?.let { BatteryFormatters.formatCapacityMah(it) } ?: notAvailable,
                    onClick = onNavigateToHealth,
                    modifier = mod
                )
            },
            right = { mod ->
                StatTile(
                    label = "Design",
                    value = healthEstimate.designCapacityMah
                        ?.takeIf { it > 0.0 }
                        ?.let { BatteryFormatters.formatCapacityMah(it) } ?: notAvailable,
                    onClick = onNavigateToHealth,
                    modifier = mod
                )
            }
        )

        // Exact "Today" card matching Main / HomeLight / HomeBangla
        CleanSectionCard(title = stringResource(R.string.label_today)) {
            MetricRowItem(
                label = "Used",
                value = todayUsedPercent?.let { "$it%" } ?: notAvailable
            )
            MetricRowItem(
                label = "Screen on",
                value = if (todayScreenOnMs > 0L) BatteryFormatters.formatDuration(todayScreenOnMs) else notAvailable
            )
        }

        // Below-fold navigation to secondary tools from Home
        CleanSectionCard(title = "Tools") {
            SettingRow(
                title = stringResource(R.string.nav_temperature),
                valueText = snapshot.temperatureC?.let { BatteryFormatters.formatTemperature(it, temperatureUnit) } ?: notAvailable,
                onClick = onNavigateToTemperature
            )
            SettingRow(
                title = stringResource(R.string.nav_overnight),
                valueText = "Test",
                onClick = onNavigateToOvernight
            )
            SettingRow(
                title = stringResource(R.string.nav_diagnosis),
                valueText = "Advice",
                onClick = onNavigateToDiagnosis
            )
        }

        if (recentSession != null) {
            CleanSectionCard(
                title = stringResource(R.string.section_recent_session),
                meta = if (recentSession.isActive) "Active" else null
            ) {
                MetricRowItem(
                    label = "${recentSession.startLevelPercent}% → ${recentSession.endLevelPercent}%",
                    value = BatteryFormatters.formatDuration(recentSession.durationMs)
                )
                MetricRowItem(
                    label = "Avg power",
                    value = recentSession.averagePowerWatts?.let { BatteryFormatters.formatPowerWatts(it) } ?: notAvailable
                )
            }
        }

        if (!backgroundServiceEnabled) {
            CleanSectionCard {
                Text(
                    text = "Background monitoring is off. On Android 8+, charging alerts may be unreliable until enabled in Settings.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Mobile Information (real device hardware & OS details)
        MobileInfoCard(
            info = mobileInfo,
            batteryTech = snapshot.technology,
            title = stringResource(R.string.section_mobile_info)
        )
    }
}

private fun computeTodayUsedPercent(snapshots: List<BatterySnapshot>): Int? {
    if (snapshots.size < 2) return null
    val ordered = snapshots.sortedBy { it.timestampMs }
    var dropped = 0
    for (i in 1 until ordered.size) {
        val diff = ordered[i - 1].levelPercent - ordered[i].levelPercent
        if (diff > 0) dropped += diff
    }
    return dropped
}

private fun previewSnapshot() = BatterySnapshot(
    timestampMs = 0L, levelPercent = 78, status = BatteryChargeStatus.CHARGING, plugType = BatteryPlugType.AC,
    temperatureC = 33.4f, voltageMv = 4120, currentMa = 1450.0, chargeCounterMah = 3100.0,
    powerWatts = 14.2, technology = "Li-ion", isScreenOn = true, hardwareCycleCount = null, chargingTechLabel = "Fast AC"
)

private fun previewHealth() = BatteryHealthEstimate(
    designCapacityMah = 4000.0, designCapacitySource = DataSourceTag.MANUAL,
    estimatedFullCapacityMah = 3640.0, estimatedCapacitySource = DataSourceTag.ESTIMATED,
    healthPercent = 91.0, remainingCapacityMah = 2839.0, confidence = ConfidenceLevel.MEDIUM,
    validSessionCount = 14, totalAnalyzedDeltaPercent = 640, degradationPercent = 9.0,
    capacityHistoryPoints = emptyList(), hardwareCycleCount = null, replacementDateEpochMs = null
)

private fun previewSession() = ChargingSession(
    startTimeMs = 0L, endTimeMs = 42L * 60_000L, startLevelPercent = 32, endLevelPercent = 78,
    plugType = BatteryPlugType.AC, averageCurrentMa = 2100.0, peakCurrentMa = 3450.0, averageVoltageMv = 4120,
    averagePowerWatts = 14.2, maxTemperatureC = 36.1f, averageTemperatureC = 34.0f, accumulatedChargeMah = 1840.0,
    estimatedFullCapacityMah = 3640.0, speedCategory = ChargeSpeedCategory.FAST, isActive = false, usedHardwareChargeCounter = true
)

private fun previewMobile() = MobileInfo(
    manufacturer = "Sample OEM", brand = "Sample", model = "Preview Device", device = "preview",
    androidVersion = "14", apiLevel = "API 34", securityPatch = "2024-10-05", buildDisplay = "PREVIEW",
    hardware = "qcom", board = "sample", supportedAbis = "arm64-v8a", totalRam = "8.00 GB",
    availableRam = "4.20 GB", screenResolution = "1080 × 2400 px", screenDensityDpi = "420 dpi", kernelVersion = "5.15.x"
)

@Preview(showBackground = true, name = "Home — Dark")
@Composable
private fun DashboardDarkPreview() {
    BatteryPilotTheme(darkTheme = true) {
        DashboardContent("Sample data", previewSnapshot(), "Charging", TemperatureUnit.CELSIUS, true, previewHealth(), 46, 3L * 3_600_000L + 12L * 60_000L, previewSession(), previewMobile(), {}, {}, {}, {}, {}, {})
    }
}

@Preview(showBackground = true, name = "Home — Light")
@Composable
private fun DashboardLightPreview() {
    BatteryPilotTheme(darkTheme = false) {
        DashboardContent("Light theme · Sample data", previewSnapshot(), "Charging", TemperatureUnit.CELSIUS, true, previewHealth(), 46, 3L * 3_600_000L + 12L * 60_000L, previewSession(), previewMobile(), {}, {}, {}, {}, {}, {})
    }
}

@Preview(showBackground = true, locale = "bn", name = "Home — Bengali")
@Composable
private fun DashboardBengaliPreview() {
    BatteryPilotTheme(darkTheme = true, useBengaliTypography = true) {
        DashboardContent("নমুনা তথ্য", previewSnapshot(), stringResource(R.string.status_charging), TemperatureUnit.CELSIUS, true, previewHealth(), 46, 3L * 3_600_000L + 12L * 60_000L, previewSession(), previewMobile(), {}, {}, {}, {}, {}, {})
    }
}
