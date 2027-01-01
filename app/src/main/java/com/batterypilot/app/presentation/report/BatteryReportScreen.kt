package com.batterypilot.app.presentation.report

import android.content.Intent
import android.widget.Toast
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.batterypilot.app.R
import com.batterypilot.app.di.AppContainer
import com.batterypilot.app.domain.model.BatteryHealthEstimate
import com.batterypilot.app.domain.model.ConfidenceLevel
import com.batterypilot.app.domain.model.DataSourceTag
import com.batterypilot.app.domain.model.DrainAnalysis
import com.batterypilot.app.domain.model.UserPreferences
import com.batterypilot.app.presentation.components.CleanSectionCard
import com.batterypilot.app.presentation.components.MetricRowItem
import com.batterypilot.app.presentation.components.PrimaryPillButton
import com.batterypilot.app.presentation.components.SecondaryPillButton
import com.batterypilot.app.presentation.components.SecondaryTopBar
import com.batterypilot.app.presentation.components.StatTile
import com.batterypilot.app.presentation.components.StatTileRow
import com.batterypilot.app.presentation.theme.BatteryPilotTheme
import com.batterypilot.app.presentation.theme.BpDimens
import com.batterypilot.app.util.formatter.BatteryFormatters
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale

@Composable
fun BatteryReportScreen(
    container: AppContainer,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val latestSnapshot by container.batteryEventMonitor.latestSnapshot.collectAsStateWithLifecycle()
    val prefs by container.preferencesRepository.preferences
        .collectAsStateWithLifecycle(initialValue = UserPreferences())
    val snapshots by container.batteryRepository.observeSnapshotsSince(0L)
        .collectAsStateWithLifecycle(initialValue = emptyList())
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

    fun shareFile(file: File, mimeType: String) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(shareIntent, "Share BatteryPilot Report"))
    }

    BatteryReportContent(
        health = health,
        drain = drain,
        snapshotCount = snapshots.size,
        sessionCount = sessions.size,
        overnightTestCount = overnightTests.count { !it.isActive },
        onExportPdf = {
            scope.launch {
                container.reportRepository.exportPdfReport()
                    .onSuccess { shareFile(it, "application/pdf") }
                    .onFailure { Toast.makeText(context, "PDF export failed", Toast.LENGTH_SHORT).show() }
            }
        },
        onExportCsv = {
            scope.launch {
                container.reportRepository.exportCsvReport()
                    .onSuccess { shareFile(it, "text/csv") }
                    .onFailure { Toast.makeText(context, "CSV export failed", Toast.LENGTH_SHORT).show() }
            }
        },
        onExportJson = {
            scope.launch {
                container.reportRepository.exportJsonBackup()
                    .onSuccess { shareFile(it, "application/json") }
                    .onFailure { Toast.makeText(context, "JSON backup failed", Toast.LENGTH_SHORT).show() }
            }
        },
        onBack = onBack
    )
}

@Composable
internal fun BatteryReportContent(
    health: BatteryHealthEstimate,
    drain: DrainAnalysis,
    snapshotCount: Int,
    sessionCount: Int,
    overnightTestCount: Int,
    onExportPdf: () -> Unit,
    onExportCsv: () -> Unit,
    onExportJson: () -> Unit,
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
            title = stringResource(R.string.report_title),
            subtitle = "Offline summary & file export",
            onBack = onBack
        )

        StatTileRow(
            left = { mod ->
                StatTile(
                    label = "Health Estimate",
                    value = health.healthPercent?.let { BatteryFormatters.formatPercent(it) }
                        ?: stringResource(R.string.label_not_available),
                    caption = health.confidence.name.replace("_", " "),
                    modifier = mod
                )
            },
            right = { mod ->
                StatTile(
                    label = "Snapshots Logged",
                    value = "$snapshotCount",
                    caption = "$sessionCount sessions",
                    modifier = mod
                )
            }
        )

        CleanSectionCard(title = "Report Summary") {
            MetricRowItem(
                label = stringResource(R.string.label_estimated_capacity),
                value = health.estimatedFullCapacityMah?.takeIf { it > 0.0 }?.let { BatteryFormatters.formatCapacityMah(it) }
                    ?: stringResource(R.string.label_not_available),
                sourceTag = health.estimatedCapacitySource
            )
            MetricRowItem(
                label = stringResource(R.string.label_design_capacity),
                value = health.designCapacityMah?.takeIf { it > 0.0 }?.let { BatteryFormatters.formatCapacityMah(it) }
                    ?: stringResource(R.string.label_not_available),
                sourceTag = health.designCapacitySource
            )
            MetricRowItem(
                label = "Screen-on drain",
                value = drain.screenOnDrainPerHour?.let { String.format(Locale.US, "%.2f%%/hr", it) }
                    ?: stringResource(R.string.label_not_available)
            )
            MetricRowItem(
                label = "Screen-off drain",
                value = drain.screenOffDrainPerHour?.let { String.format(Locale.US, "%.2f%%/hr", it) }
                    ?: stringResource(R.string.label_not_available)
            )
            MetricRowItem(
                label = "Average deep sleep",
                value = drain.avgDeepSleepPercent?.let { String.format(Locale.US, "%.1f%%", it) }
                    ?: stringResource(R.string.label_not_available)
            )
            MetricRowItem(
                label = "Completed overnight tests",
                value = "$overnightTestCount"
            )
        }

        CleanSectionCard(title = "Export Locally") {
            Text(
                text = "Files are generated directly on your device using Android PdfDocument and local Room storage. Nothing is uploaded anywhere.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(12.dp))
            PrimaryPillButton(text = "Export PDF Report", onClick = onExportPdf)
            Spacer(modifier = Modifier.height(10.dp))
            SecondaryPillButton(text = "Export CSV Data", onClick = onExportCsv)
            Spacer(modifier = Modifier.height(10.dp))
            SecondaryPillButton(text = "Export JSON Backup", onClick = onExportJson)
        }
    }
}

private fun sampleReportHealth() = BatteryHealthEstimate(
    designCapacityMah = 5000.0,
    designCapacitySource = DataSourceTag.MANUAL,
    estimatedFullCapacityMah = 4480.0,
    estimatedCapacitySource = DataSourceTag.ESTIMATED,
    healthPercent = 89.6,
    remainingCapacityMah = 3490.0,
    confidence = ConfidenceLevel.HIGH,
    validSessionCount = 14,
    totalAnalyzedDeltaPercent = 640,
    degradationPercent = 10.4,
    capacityHistoryPoints = emptyList(),
    hardwareCycleCount = null,
    replacementDateEpochMs = null
)

private fun sampleReportDrain() = DrainAnalysis(
    hourlyDrainPercent = 3.2,
    dailyDrainPercent = 76.8,
    screenOnDrainPerHour = 8.4,
    screenOffDrainPerHour = 0.72,
    idleDrainPerHour = 0.65,
    overnightDrainAvgPerHour = 0.86,
    avgDeepSleepPercent = 88.4,
    dischargeRateMa = -310.0,
    screenOnDurationMs = 4L * 3_600_000L,
    screenOffDurationMs = 11L * 3_600_000L,
    avgChargingDurationMs = 52L * 60_000L,
    avgDischargingDurationMs = 14L * 3_600_000L
)

@Preview(showBackground = true, name = "Battery Report — Dark")
@Composable
private fun BatteryReportDarkPreview() {
    BatteryPilotTheme(darkTheme = true) {
        BatteryReportContent(sampleReportHealth(), sampleReportDrain(), 420, 18, 5, {}, {}, {}, {})
    }
}

@Preview(showBackground = true, name = "Battery Report — Light")
@Composable
private fun BatteryReportLightPreview() {
    BatteryPilotTheme(darkTheme = false) {
        BatteryReportContent(sampleReportHealth(), sampleReportDrain(), 420, 18, 5, {}, {}, {}, {})
    }
}

@Preview(showBackground = true, locale = "bn", name = "Battery Report — Bengali")
@Composable
private fun BatteryReportBengaliPreview() {
    BatteryPilotTheme(darkTheme = true, useBengaliTypography = true) {
        BatteryReportContent(sampleReportHealth(), sampleReportDrain(), 420, 18, 5, {}, {}, {}, {})
    }
}
