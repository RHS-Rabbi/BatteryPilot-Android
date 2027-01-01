package com.batterypilot.app.presentation.onboarding

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.batterypilot.app.di.AppContainer
import com.batterypilot.app.domain.model.DeviceCapabilities
import com.batterypilot.app.presentation.components.BatteryRing
import com.batterypilot.app.presentation.components.CleanSectionCard
import com.batterypilot.app.presentation.components.PageHeader
import com.batterypilot.app.presentation.components.PrimaryPillButton
import com.batterypilot.app.presentation.components.SecondaryTopBar
import com.batterypilot.app.presentation.components.SettingRow
import com.batterypilot.app.presentation.theme.BatteryPilotTheme
import com.batterypilot.app.presentation.theme.BpDimens
import com.batterypilot.app.service.monitoring.BatteryMonitorForegroundService
import kotlinx.coroutines.launch

@Composable
fun OnboardingScreen(
    container: AppContainer,
    onBack: (() -> Unit)? = null,
    onFinish: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val capabilities = remember { container.deviceCapabilityDetector.detect() }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            scope.launch {
                container.preferencesRepository.setBackgroundServiceEnabled(true)
                BatteryMonitorForegroundService.start(context)
            }
        }
    }

    OnboardingContent(
        capabilities = capabilities,
        onBack = onBack,
        onEnableService = {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                !container.notificationHelper.canPostNotifications()
            ) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                scope.launch {
                    container.preferencesRepository.setBackgroundServiceEnabled(true)
                    BatteryMonitorForegroundService.start(context)
                }
            }
        },
        onOpenBatterySettings = {
            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.fromParts("package", context.packageName, null)
            }
            context.startActivity(intent)
        },
        onOpenUsageAccess = {
            context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
        },
        onContinue = {
            scope.launch {
                container.preferencesRepository.setOnboardingCompleted(true)
                onFinish()
            }
        }
    )
}

@Composable
internal fun OnboardingContent(
    capabilities: DeviceCapabilities,
    onBack: (() -> Unit)?,
    onEnableService: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    onOpenUsageAccess: () -> Unit,
    onContinue: () -> Unit
) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = BpDimens.ScreenHorizontalPadding, vertical = 14.dp)
            ) {
                PrimaryPillButton(text = if (onBack != null) "Done" else "Get started", onClick = onContinue)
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
            if (onBack != null) {
                SecondaryTopBar(
                    title = "Welcome",
                    subtitle = "Private, offline battery monitor",
                    onBack = onBack
                )
            } else {
                PageHeader(
                    title = "Welcome",
                    subtitle = "Private, offline battery monitor"
                )
            }

            Spacer(modifier = Modifier.height(2.dp))
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                BatteryRing(
                    progress = 1f,
                    primaryText = "BP",
                    secondaryText = "BatteryPilot",
                    size = BpDimens.RingSize
                )
            }
            Spacer(modifier = Modifier.height(4.dp))

            // Exact Permissions card matching Onboarding_97018198.png
            CleanSectionCard(title = "Permissions") {
                SettingRow("Notifications", valueText = "For alerts", onClick = onEnableService)
                SettingRow("Battery optimization", valueText = "Reliable monitoring", onClick = onOpenBatterySettings)
                SettingRow("Usage access", valueText = "Optional", onClick = onOpenUsageAccess)
            }

            // Exact Privacy note matching Onboarding_97018198.png
            CleanSectionCard {
                Text(
                    text = "No account, no ads, no tracking. Your data stays on this phone.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            if (capabilities.notes.isNotEmpty()) {
                CleanSectionCard(title = "OEM guide (${capabilities.manufacturer})") {
                    capabilities.notes.forEach { note ->
                        Text(
                            text = "• $note",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 2.dp)
                        )
                    }
                }
            }
        }
    }
}

private fun sampleCaps() = DeviceCapabilities("Sample Phone", "Sample OEM", "14", 34, true, true, true, true, false, listOf("Allow unrestricted background use if alerts are enabled."))

@Preview(showBackground = true, name = "Onboarding — Dark")
@Composable
private fun OnboardingDarkPreview() { BatteryPilotTheme(darkTheme = true) { OnboardingContent(sampleCaps(), null, {}, {}, {}, {}) } }

@Preview(showBackground = true, name = "Onboarding — Light")
@Composable
private fun OnboardingLightPreview() { BatteryPilotTheme(darkTheme = false) { OnboardingContent(sampleCaps(), null, {}, {}, {}, {}) } }

@Preview(showBackground = true, locale = "bn", name = "Onboarding — Bengali")
@Composable
private fun OnboardingBengaliPreview() { BatteryPilotTheme(darkTheme = true, useBengaliTypography = true) { OnboardingContent(sampleCaps(), null, {}, {}, {}, {}) } }
