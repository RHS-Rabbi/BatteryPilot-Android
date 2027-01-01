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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.batterypilot.app.R
import com.batterypilot.app.di.AppContainer
import com.batterypilot.app.domain.model.DeviceCapabilities
import com.batterypilot.app.presentation.components.CleanSectionCard
import com.batterypilot.app.presentation.components.PageHeader
import com.batterypilot.app.presentation.components.PrimaryPillButton
import com.batterypilot.app.presentation.components.SecondaryPillButton
import com.batterypilot.app.presentation.components.SecondaryTopBar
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
    onContinue: () -> Unit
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
        if (onBack != null) {
            SecondaryTopBar(
                title = stringResource(R.string.onboarding_title),
                subtitle = "OEM guide & offline permissions",
                onBack = onBack
            )
        } else {
            Spacer(modifier = Modifier.height(8.dp))
            PageHeader(
                title = stringResource(R.string.onboarding_title),
                subtitle = "100% offline battery monitoring for Android 8.0+"
            )
        }

        Text(
            text = "Zero accounts, zero ads, zero internet permission. All battery logs stay strictly on your device.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        CleanSectionCard(title = "Optional Background Monitoring") {
            Text(
                text = "On Android 8+, static power receivers cannot be relied upon for charging alerts. Enabling the optional event-driven foreground service shows a quiet persistent notification (mA, W, temperature) with zero wake locks.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(12.dp))
            SecondaryPillButton(
                text = "Enable Live Background Service",
                onClick = onEnableService
            )
        }

        CleanSectionCard(title = "OEM Battery Guide (${capabilities.manufacturer})") {
            capabilities.notes.forEach { note ->
                Text(
                    text = "• $note",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 3.dp)
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            SecondaryPillButton(
                text = "Open App Battery Settings",
                onClick = onOpenBatterySettings
            )
        }

        CleanSectionCard(title = "Permissions Explanation") {
            Text(
                text = "• Notifications (Android 13+): Charging alerts, repeating alarm & live monitor.\n• Foreground Service: Only active when enabled above.\n• Usage Access (optional): Screen-Time view only; never per-app battery usage.\n• INTERNET: Not requested.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Spacer(modifier = Modifier.height(4.dp))
        PrimaryPillButton(
            text = stringResource(R.string.action_continue_dashboard),
            onClick = onContinue
        )
        Spacer(modifier = Modifier.height(8.dp))
    }
}

private fun sampleCapabilities() = DeviceCapabilities(
    model = "Sample Phone",
    manufacturer = "Sample OEM",
    androidVersion = "14",
    sdkInt = 34,
    supportsCurrentNow = true,
    supportsCurrentAverage = true,
    supportsChargeCounter = true,
    supportsCycleCountApi = true,
    isDualCellFastChargeLikely = false,
    notes = listOf(
        "Allow unrestricted background battery use if you enable alerts.",
        "Pin BatteryPilot in Recents on aggressive OEM skins."
    )
)

@Preview(showBackground = true, name = "Onboarding — Dark")
@Composable
private fun OnboardingDarkPreview() {
    BatteryPilotTheme(darkTheme = true) {
        OnboardingContent(sampleCapabilities(), null, {}, {}, {})
    }
}

@Preview(showBackground = true, name = "Onboarding — Light")
@Composable
private fun OnboardingLightPreview() {
    BatteryPilotTheme(darkTheme = false) {
        OnboardingContent(sampleCapabilities(), null, {}, {}, {})
    }
}

@Preview(showBackground = true, locale = "bn", name = "Onboarding — Bengali")
@Composable
private fun OnboardingBengaliPreview() {
    BatteryPilotTheme(darkTheme = true, useBengaliTypography = true) {
        OnboardingContent(sampleCapabilities(), null, {}, {}, {})
    }
}
