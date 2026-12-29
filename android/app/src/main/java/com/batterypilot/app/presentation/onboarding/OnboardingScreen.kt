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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.batterypilot.app.di.AppContainer
import com.batterypilot.app.presentation.components.CleanSectionCard
import com.batterypilot.app.service.monitoring.BatteryMonitorForegroundService
import kotlinx.coroutines.launch

@Composable
fun OnboardingScreen(
    container: AppContainer,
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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = "Welcome to BatteryPilot",
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onBackground
        )
        Text(
            text = "Privacy-first, 100% offline battery monitoring for Android 8.0+ devices. Zero accounts, zero ads, zero internet permission.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        CleanSectionCard(title = "Optional Background Monitoring") {
            Text(
                text = "On Android 8+, static power receivers cannot be relied upon for charging alerts. Enabling the optional event-driven foreground service shows a quiet persistent notification (mA, W, temperature) with zero wake locks. When off, charging alerts and screen-on/off tracking may be unreliable.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(10.dp))
            Button(
                onClick = {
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
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Enable Live Background Service")
            }
        }

        CleanSectionCard(title = "OEM Battery Optimization Guide (${capabilities.manufacturer})") {
            capabilities.notes.forEach { note ->
                Text(
                    text = "• $note",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 3.dp)
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedButton(
                onClick = {
                    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                        data = Uri.fromParts("package", context.packageName, null)
                    }
                    context.startActivity(intent)
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Open App Battery Settings")
            }
        }

        CleanSectionCard(title = "Permissions Explanation") {
            Text(
                text = "• Notifications (Android 13+): For charging alerts, repeating charge-limit alarm, and live monitoring.\n• Foreground Service: Only active if you opt in above.\n• Usage Access (optional): Only for the Screen-Time view; never shows per-app battery usage.\n• INTERNET: Not requested.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Button(
            onClick = {
                scope.launch {
                    container.preferencesRepository.setOnboardingCompleted(true)
                    onFinish()
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Continue to Dashboard")
        }
        Spacer(modifier = Modifier.height(12.dp))
    }
}
