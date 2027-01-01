package com.batterypilot.app.presentation.report

import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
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
import com.batterypilot.app.domain.model.UserPreferences
import com.batterypilot.app.presentation.components.CleanSectionCard
import com.batterypilot.app.presentation.components.MetricRowItem
import com.batterypilot.app.presentation.components.PrimaryPillButton
import com.batterypilot.app.presentation.components.SecondaryTopBar
import com.batterypilot.app.presentation.components.SettingRow
import com.batterypilot.app.presentation.theme.BatteryPilotTheme
import com.batterypilot.app.presentation.theme.BpDimens
import com.batterypilot.app.util.calculator.BatteryCalculators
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
    val snapshots by container.batteryRepository.observeSnapshotsSince(
        System.currentTimeMillis() - 30L * 24 * 3_600_000L
    ).collectAsStateWithLifecycle(initialValue = emptyList())
    val sessions by container.batteryRepository.observeChargingSessions()
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val completedCapSessions by container.batteryRepository.observeCompletedCapacitySessions()
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val cumulativeChargedPct by container.batteryRepository.observeCumulativeChargedPercent()
        .collectAsStateWithLifecycle(initialValue = 0.0)

    val deviceModel = remember {
        val info = container.deviceInfoReader.read()
        "${info.brand} ${info.model}"
    }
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
    val tempStats = remember(snapshots) { container.computeTemperatureStatsUseCase(snapshots) }
    val cycles = BatteryCalculators.calculateEquivalentCycles(cumulativeChargedPct)
        .takeIf { it > 0.0 }
        ?.let { String.format(Locale.US, "%.0f", it) }

    fun shareFile(file: File, mimeType: String) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(shareIntent, "Share BatteryPilot Report"))
    }

    val exportPdf: () -> Unit = {
        scope.launch {
            container.reportRepository.exportPdfReport()
                .onSuccess { shareFile(it, "application/pdf") }
                .onFailure { Toast.makeText(context, "PDF export failed", Toast.LENGTH_SHORT).show() }
        }
    }
    val exportCsv: () -> Unit = {
        scope.launch {
            container.reportRepository.exportCsvReport()
                .onSuccess { shareFile(it, "text/csv") }
                .onFailure { Toast.makeText(context, "CSV export failed", Toast.LENGTH_SHORT).show() }
        }
    }

    BatteryReportContent(
        deviceName = deviceModel,
        health = health,
        cyclesDisplay = latestSnapshot.hardwareCycleCount?.toString() ?: cycles,
        sessionCount = sessions.size,
        maxTempDisplay = tempStats.maxC?.let { BatteryFormatters.formatTemperature(it, prefs.temperatureUnit) },
        onExportPdf = exportPdf,
        onExportCsv = exportCsv,
        onBack = onBack
    )
}

@Composable
internal fun BatteryReportContent(
    deviceName: String,
    health: BatteryHealthEstimate,
    cyclesDisplay: String?,
    sessionCount: Int,
    maxTempDisplay: String?,
    onExportPdf: () -> Unit,
    onExportCsv: () -> Unit,
    onBack: () -> Unit
) {
    val notAvailable = stringResource(R.string.label_not_available)

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = BpDimens.ScreenHorizontalPadding, vertical = 14.dp)
            ) {
                PrimaryPillButton(text = "Create report", onClick = onExportPdf)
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
                title = "Battery report",
                subtitle = "Last 30 days",
                onBack = onBack
            )

            // Exact match to Report_4ed204b6.png
            CleanSectionCard(title = "Summary") {
                MetricRowItem("Device", deviceName)
                MetricRowItem("Health (est.)", health.healthPercent?.let { BatteryFormatters.formatPercent(it, 0) } ?: notAvailable)
                MetricRowItem("Cycles (est.)", cyclesDisplay ?: notAvailable)
                MetricRowItem("Charging sessions", "$sessionCount")
                MetricRowItem("Max temperature", maxTempDisplay ?: notAvailable)
            }

            CleanSectionCard(title = "Export") {
                SettingRow(title = "PDF report", valueText = "Share", onClick = onExportPdf)
                SettingRow(title = "CSV data", valueText = "Share", onClick = onExportCsv)
            }
        }
    }
}

private fun sampleHealth() = BatteryHealthEstimate(4000.0, DataSourceTag.MANUAL, 3640.0, DataSourceTag.ESTIMATED, 91.0, 2839.0, ConfidenceLevel.MEDIUM, 14, 640, 9.0, emptyList(), null, null)

@Preview(showBackground = true, name = "Report — Dark")
@Composable
private fun ReportDarkPreview() { BatteryPilotTheme(darkTheme = true) { BatteryReportContent("Sample Device", sampleHealth(), "212", 24, "39.2 °C", {}, {}, {}) } }

@Preview(showBackground = true, name = "Report — Light")
@Composable
private fun ReportLightPreview() { BatteryPilotTheme(darkTheme = false) { BatteryReportContent("Sample Device", sampleHealth(), "212", 24, "39.2 °C", {}, {}, {}) } }

@Preview(showBackground = true, locale = "bn", name = "Report — Bengali")
@Composable
private fun ReportBengaliPreview() { BatteryPilotTheme(darkTheme = true, useBengaliTypography = true) { BatteryReportContent("Sample Device", sampleHealth(), "212", 24, "39.2 °C", {}, {}, {}) } }
