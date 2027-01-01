package com.batterypilot.app.presentation.dashboard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import com.batterypilot.app.presentation.components.PrimaryPillButton
import com.batterypilot.app.presentation.components.SettingRow
import com.batterypilot.app.presentation.components.StatTile
import com.batterypilot.app.presentation.components.StatTileRow
import com.batterypilot.app.presentation.theme.BatteryPilotTheme
import com.batterypilot.app.presentation.theme.BpDimens
import com.batterypilot.app.presentation.theme.PrimaryButtonShape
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

    DashboardContent(
        snapshot = snapshot,
        statusText = statusText,
        temperatureUnit = prefs.temperatureUnit,
        backgroundServiceEnabled = prefs.backgroundServiceEnabled,
        healthEstimate = healthEstimate,
        todayUsedPercent = todayUsedPercent,
        todayScreenOnMs = todayDrain.screenOnDurationMs,
        recentSession = sessions.firstOrNull(),
        mobileInfo = mobileInfo,
        onRefresh = { container.batteryEventMonitor.refreshNow() },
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
    snapshot: BatterySnapshot,
    statusText: String,
    temperatureUnit: TemperatureUnit,
    backgroundServiceEnabled: Boolean,
    healthEstimate: BatteryHealthEstimate,
    todayUsedPercent: Int?,
    todayScreenOnMs: Long,
    recentSession: ChargingSession?,
    mobileInfo: MobileInfo,
    onRefresh: () -> Unit,
    onNavigateToHealth: () -> Unit,
    onNavigateToCharging: () -> Unit,
    onNavigateToTemperature: () -> Unit,
    onNavigateToOvernight: () -> Unit,
    onNavigateToDiagnosis: () -> Unit,
    onNavigateToStatistics: () -> Unit
) {
    val isCharging = snapshot.status == BatteryChargeStatus.CHARGING
    val isTempHigh = (snapshot.temperatureC ?: 0f) >= 40f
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
            subtitle = stringResource(R.string.dashboard_subtitle),
            trailing = {
                OutlinedButton(
                    onClick = onRefresh,
                    shape = PrimaryButtonShape,
                    modifier = Modifier.heightIn(min = BpDimens.MinTouchTarget)
                ) {
                    Text(
                        text = stringResource(R.string.action_refresh),
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        )

        // Hero 190dp circular battery ring with gentle liquid wave while charging
        CleanSectionCard {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                BatteryRing(
                    progress = snapshot.levelPercent / 100f,
                    primaryText = "${snapshot.levelPercent}%",
                    secondaryText = statusText,
                    isCharging = isCharging,
                    isWarning = isTempHigh,
                    size = BpDimens.RingSize
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = listOf(
                        snapshot.chargingTechLabel ?: snapshot.plugType.name.replace("_", " "),
                        snapshot.powerWatts?.let { BatteryFormatters.formatPowerWatts(it) } ?: "Power N/A",
                        snapshot.technology ?: "Battery N/A"
                    ).joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (!backgroundServiceEnabled) {
            CleanSectionCard(title = "Background Alerts Off") {
                Text(
                    text = "On Android 8+, charging alerts and screen-on/off drain tracking may be unreliable while the optional background service is turned off. You can enable it anytime in Settings.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Equal-height 2-column stat tile grid
        StatTileRow(
            left = { mod ->
                StatTile(
                    label = stringResource(R.string.nav_health),
                    value = healthEstimate.healthPercent?.let { BatteryFormatters.formatPercent(it) } ?: notAvailable,
                    caption = healthEstimate.confidence.name.replace("_", " "),
                    onClick = onNavigateToHealth,
                    modifier = mod
                )
            },
            right = { mod ->
                StatTile(
                    label = stringResource(R.string.nav_temperature),
                    value = snapshot.temperatureC?.let { BatteryFormatters.formatTemperature(it, temperatureUnit) } ?: notAvailable,
                    caption = if (snapshot.temperatureC != null) "Tap for details" else "Unavailable",
                    isWarning = isTempHigh,
                    animateValue = true,
                    onClick = onNavigateToTemperature,
                    modifier = mod
                )
            }
        )

        StatTileRow(
            left = { mod ->
                StatTile(
                    label = stringResource(R.string.label_voltage),
                    value = snapshot.voltageMv?.let { BatteryFormatters.formatVoltage(it) } ?: notAvailable,
                    caption = if (snapshot.voltageMv != null) stringResource(R.string.source_measured) else "Unavailable",
                    modifier = mod
                )
            },
            right = { mod ->
                StatTile(
                    label = stringResource(R.string.label_current),
                    value = snapshot.currentMa?.let { BatteryFormatters.formatCurrentMa(it) } ?: notAvailable,
                    caption = if (snapshot.currentMa != null) stringResource(R.string.source_measured) else "Unavailable",
                    animateValue = true,
                    onClick = onNavigateToCharging,
                    modifier = mod
                )
            }
        )

        StatTileRow(
            left = { mod ->
                StatTile(
                    label = stringResource(R.string.label_estimated_capacity),
                    value = healthEstimate.estimatedFullCapacityMah
                        ?.takeIf { it > 0.0 }
                        ?.let { BatteryFormatters.formatCapacityMah(it) } ?: notAvailable,
                    caption = healthEstimate.estimatedCapacitySource.name.lowercase().replaceFirstChar { it.uppercase() },
                    modifier = mod
                )
            },
            right = { mod ->
                StatTile(
                    label = stringResource(R.string.label_design_capacity),
                    value = healthEstimate.designCapacityMah
                        ?.takeIf { it > 0.0 }
                        ?.let { BatteryFormatters.formatCapacityMah(it) } ?: notAvailable,
                    caption = healthEstimate.designCapacitySource.name.lowercase().replaceFirstChar { it.uppercase() },
                    modifier = mod
                )
            }
        )

        // Today card with used % and screen-on time
        CleanSectionCard(title = stringResource(R.string.label_today), meta = "Local readings") {
            StatTileRow(
                left = { mod ->
                    StatTile(
                        label = "Battery Used",
                        value = todayUsedPercent?.let { "$it%" } ?: notAvailable,
                        caption = if (todayUsedPercent != null) "Estimated from logs" else "Needs more snapshots",
                        modifier = mod
                    )
                },
                right = { mod ->
                    StatTile(
                        label = "Screen-On Time",
                        value = if (todayScreenOnMs > 0L) BatteryFormatters.formatDuration(todayScreenOnMs) else notAvailable,
                        caption = "Tracked while active",
                        onClick = onNavigateToStatistics,
                        modifier = mod
                    )
                }
            )
            Spacer(modifier = Modifier.height(12.dp))
            PrimaryPillButton(
                text = stringResource(R.string.action_open_health),
                onClick = onNavigateToHealth
            )
        }

        // Quick Tools from Home: Temperature, Overnight Test, Diagnosis
        CleanSectionCard(title = "Battery Tools") {
            SettingRow(
                title = stringResource(R.string.nav_temperature),
                subtitle = "Peak history, sensor notes & trend graph",
                onClick = onNavigateToTemperature
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            SettingRow(
                title = stringResource(R.string.nav_overnight),
                subtitle = "Measure standby drain & deep sleep %",
                onClick = onNavigateToOvernight
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            SettingRow(
                title = stringResource(R.string.nav_diagnosis),
                subtitle = "Protection advice & optional screen time",
                onClick = onNavigateToDiagnosis
            )
        }

        // Recent charging session
        CleanSectionCard(
            title = stringResource(R.string.section_recent_session),
            meta = if (recentSession?.isActive == true) "Active" else null
        ) {
            if (recentSession == null) {
                Text(
                    text = stringResource(R.string.empty_charging_sessions),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                MetricRowItem(
                    label = "${recentSession.startLevelPercent}% → ${recentSession.endLevelPercent}%",
                    value = BatteryFormatters.formatDuration(recentSession.durationMs)
                )
                MetricRowItem(
                    label = stringResource(R.string.label_avg_power),
                    value = recentSession.averagePowerWatts?.let { BatteryFormatters.formatPowerWatts(it) } ?: notAvailable
                )
            }
        }

        // Mobile Information card (real device hardware & OS details)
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

private fun previewDashboardSnapshot() = BatterySnapshot(
    timestampMs = 0L,
    levelPercent = 78,
    status = BatteryChargeStatus.CHARGING,
    plugType = BatteryPlugType.AC,
    temperatureC = 33.4f,
    voltageMv = 4120,
    currentMa = 2450.0,
    chargeCounterMah = 3100.0,
    powerWatts = 10.1,
    technology = "Li-ion",
    isScreenOn = true,
    hardwareCycleCount = null,
    chargingTechLabel = "Fast AC"
)

private fun previewDashboardHealth() = BatteryHealthEstimate(
    designCapacityMah = 5000.0,
    designCapacitySource = DataSourceTag.MANUAL,
    estimatedFullCapacityMah = 4460.0,
    estimatedCapacitySource = DataSourceTag.ESTIMATED,
    healthPercent = 89.2,
    remainingCapacityMah = 3478.0,
    confidence = ConfidenceLevel.MEDIUM,
    validSessionCount = 6,
    totalAnalyzedDeltaPercent = 290,
    degradationPercent = 10.8,
    capacityHistoryPoints = emptyList(),
    hardwareCycleCount = null,
    replacementDateEpochMs = null
)

private fun previewDashboardSession() = ChargingSession(
    startTimeMs = 0L,
    endTimeMs = 45L * 60_000L,
    startLevelPercent = 25,
    endLevelPercent = 80,
    plugType = BatteryPlugType.AC,
    averageCurrentMa = 2100.0,
    peakCurrentMa = 2900.0,
    averageVoltageMv = 4150,
    averagePowerWatts = 8.7,
    maxTemperatureC = 36.2f,
    averageTemperatureC = 34.0f,
    accumulatedChargeMah = 2450.0,
    estimatedFullCapacityMah = 4455.0,
    speedCategory = ChargeSpeedCategory.FAST,
    isActive = false,
    usedHardwareChargeCounter = true
)

private fun previewMobileInfo() = MobileInfo(
    manufacturer = "Sample OEM",
    brand = "Sample",
    model = "Preview Device",
    device = "preview",
    androidVersion = "14",
    apiLevel = "API 34",
    securityPatch = "2024-10-05",
    buildDisplay = "PREVIEW_BUILD",
    hardware = "qcom",
    board = "sample",
    supportedAbis = "arm64-v8a",
    totalRam = "8.00 GB",
    availableRam = "4.20 GB",
    screenResolution = "1080 × 2400 px",
    screenDensityDpi = "420 dpi",
    kernelVersion = "5.15.x"
)

@Preview(showBackground = true, name = "Home — Dark")
@Composable
private fun DashboardDarkPreview() {
    BatteryPilotTheme(darkTheme = true) {
        DashboardContent(
            snapshot = previewDashboardSnapshot(),
            statusText = "Charging · Sample",
            temperatureUnit = TemperatureUnit.CELSIUS,
            backgroundServiceEnabled = false,
            healthEstimate = previewDashboardHealth(),
            todayUsedPercent = 34,
            todayScreenOnMs = 3L * 3_600_000L + 18L * 60_000L,
            recentSession = previewDashboardSession(),
            mobileInfo = previewMobileInfo(),
            onRefresh = {}, onNavigateToHealth = {}, onNavigateToCharging = {},
            onNavigateToTemperature = {}, onNavigateToOvernight = {}, onNavigateToDiagnosis = {}, onNavigateToStatistics = {}
        )
    }
}

@Preview(showBackground = true, name = "Home — Light")
@Composable
private fun DashboardLightPreview() {
    BatteryPilotTheme(darkTheme = false) {
        DashboardContent(
            snapshot = previewDashboardSnapshot(),
            statusText = "Charging · Sample",
            temperatureUnit = TemperatureUnit.CELSIUS,
            backgroundServiceEnabled = false,
            healthEstimate = previewDashboardHealth(),
            todayUsedPercent = 34,
            todayScreenOnMs = 3L * 3_600_000L + 18L * 60_000L,
            recentSession = previewDashboardSession(),
            mobileInfo = previewMobileInfo(),
            onRefresh = {}, onNavigateToHealth = {}, onNavigateToCharging = {},
            onNavigateToTemperature = {}, onNavigateToOvernight = {}, onNavigateToDiagnosis = {}, onNavigateToStatistics = {}
        )
    }
}

@Preview(showBackground = true, locale = "bn", name = "Home — Bengali")
@Composable
private fun DashboardBengaliPreview() {
    BatteryPilotTheme(darkTheme = true, useBengaliTypography = true) {
        DashboardContent(
            snapshot = previewDashboardSnapshot(),
            statusText = stringResource(R.string.status_charging),
            temperatureUnit = TemperatureUnit.CELSIUS,
            backgroundServiceEnabled = false,
            healthEstimate = previewDashboardHealth(),
            todayUsedPercent = 34,
            todayScreenOnMs = 3L * 3_600_000L + 18L * 60_000L,
            recentSession = previewDashboardSession(),
            mobileInfo = previewMobileInfo(),
            onRefresh = {}, onNavigateToHealth = {}, onNavigateToCharging = {},
            onNavigateToTemperature = {}, onNavigateToOvernight = {}, onNavigateToDiagnosis = {}, onNavigateToStatistics = {}
        )
    }
}
