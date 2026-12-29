package com.batterypilot.app

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.batterypilot.app.domain.model.ThemeMode
import com.batterypilot.app.presentation.components.LocalAnimationsActive
import com.batterypilot.app.presentation.components.rememberAreAnimationsAllowed
import com.batterypilot.app.presentation.navigation.BatteryPilotRoot
import com.batterypilot.app.presentation.theme.BatteryPilotTheme

class MainActivity : AppCompatActivity() {

    private val app: BatteryPilotApp
        get() = application as BatteryPilotApp

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            // Use null initialValue so we wait for real DataStore state instead of flashing
            // default English / Onboarding on startup or after Activity recreation.
            val prefs by app.container.preferencesRepository.preferences
                .collectAsStateWithLifecycle(initialValue = null)

            val loadedPrefs = prefs
            if (loadedPrefs == null) {
                BatteryPilotTheme(darkTheme = isSystemInDarkTheme(), amoledBlack = false) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.background)
                    )
                }
                return@setContent
            }

            val darkTheme = when (loadedPrefs.themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.DARK, ThemeMode.AMOLED -> true
                ThemeMode.LIGHT -> false
            }
            val amoled = loadedPrefs.themeMode == ThemeMode.AMOLED
            val animationsAllowed = rememberAreAnimationsAllowed(loadedPrefs.animationsEnabled)

            CompositionLocalProvider(LocalAnimationsActive provides animationsAllowed) {
                BatteryPilotTheme(darkTheme = darkTheme, amoledBlack = amoled) {
                    BatteryPilotRoot(
                        container = app.container,
                        showOnboarding = !loadedPrefs.onboardingCompleted
                    )
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        app.container.batteryEventMonitor.startObserving()
    }

    override fun onStop() {
        super.onStop()
        app.container.batteryEventMonitor.stopObserving()
    }
}
