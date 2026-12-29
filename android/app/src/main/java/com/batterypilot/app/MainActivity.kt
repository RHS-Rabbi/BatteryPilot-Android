package com.batterypilot.app

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.batterypilot.app.domain.model.ThemeMode
import com.batterypilot.app.domain.model.UserPreferences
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
            val prefs by app.container.preferencesRepository.preferences
                .collectAsStateWithLifecycle(initialValue = UserPreferences())

            LaunchedEffect(prefs.language) {
                val targetLocales = LocaleListCompat.forLanguageTags(prefs.language.tag)
                if (AppCompatDelegate.getApplicationLocales() != targetLocales) {
                    AppCompatDelegate.setApplicationLocales(targetLocales)
                }
            }

            val darkTheme = when (prefs.themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.DARK, ThemeMode.AMOLED -> true
                ThemeMode.LIGHT -> false
            }
            val amoled = prefs.themeMode == ThemeMode.AMOLED
            val animationsAllowed = rememberAreAnimationsAllowed(prefs.animationsEnabled)

            CompositionLocalProvider(LocalAnimationsActive provides animationsAllowed) {
                BatteryPilotTheme(darkTheme = darkTheme, amoledBlack = amoled) {
                    BatteryPilotRoot(
                        container = app.container,
                        showOnboarding = !prefs.onboardingCompleted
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
