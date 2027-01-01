package com.batterypilot.app.presentation.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration

@Immutable
data class BatteryPilotExtendedColors(
    val ringTrack: Color,
    val accentGreen: Color,
    val warningOrange: Color,
    val navSelectedPill: Color,
    val cardBorder: Color,
    val isBengali: Boolean = false
)

val LocalBpColors = staticCompositionLocalOf {
    BatteryPilotExtendedColors(
        ringTrack = BpDarkRingTrack,
        accentGreen = BpDarkAccent,
        warningOrange = BpDarkWarning,
        navSelectedPill = BpDarkSelectedNav,
        cardBorder = BpDarkCardBorder
    )
}

private val DarkColorScheme = darkColorScheme(
    primary = BpDarkAccent,
    onPrimary = BpDarkOnAccent,
    primaryContainer = BpDarkSelectedNav,
    onPrimaryContainer = BpDarkAccent,
    secondary = BpDarkWarning,
    onSecondary = Color(0xFF2B1800),
    background = BpDarkBackground,
    onBackground = BpDarkTextPrimary,
    surface = BpDarkCard,
    onSurface = BpDarkTextPrimary,
    surfaceVariant = BpDarkRingTrack,
    onSurfaceVariant = BpDarkTextSecondary,
    outline = BpDarkCardBorder,
    error = BpDarkError
)

private val AmoledColorScheme = DarkColorScheme.copy(
    background = BpAmoledBackground,
    surface = BpAmoledCard,
    outline = BpAmoledBorder
)

private val LightColorScheme = lightColorScheme(
    primary = BpLightAccent,
    onPrimary = BpLightOnAccent,
    primaryContainer = BpLightSelectedNav,
    onPrimaryContainer = BpLightAccent,
    secondary = BpLightWarning,
    onSecondary = Color.White,
    background = BpLightBackground,
    onBackground = BpLightTextPrimary,
    surface = BpLightCard,
    onSurface = BpLightTextPrimary,
    surfaceVariant = BpLightRingTrack,
    onSurfaceVariant = BpLightTextSecondary,
    outline = BpLightCardBorder,
    error = BpLightError
)

@Composable
fun BatteryPilotTheme(
    darkTheme: Boolean = true,
    amoledBlack: Boolean = false,
    useBengaliTypography: Boolean? = null,
    content: @Composable () -> Unit
) {
    val configuration = LocalConfiguration.current
    val locale = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.N) {
        configuration.locales[0]
    } else {
        @Suppress("DEPRECATION")
        configuration.locale
    }
    val isBengali = useBengaliTypography ?: (locale?.language == "bn")

    val scheme = when {
        amoledBlack -> AmoledColorScheme
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }
    val extended = if (darkTheme || amoledBlack) {
        BatteryPilotExtendedColors(
            ringTrack = BpDarkRingTrack,
            accentGreen = BpDarkAccent,
            warningOrange = BpDarkWarning,
            navSelectedPill = BpDarkSelectedNav,
            cardBorder = if (amoledBlack) BpAmoledBorder else BpDarkCardBorder,
            isBengali = isBengali
        )
    } else {
        BatteryPilotExtendedColors(
            ringTrack = BpLightRingTrack,
            accentGreen = BpLightAccent,
            warningOrange = BpLightWarning,
            navSelectedPill = BpLightSelectedNav,
            cardBorder = BpLightCardBorder,
            isBengali = isBengali
        )
    }

    CompositionLocalProvider(LocalBpColors provides extended) {
        MaterialTheme(
            colorScheme = scheme,
            typography = buildBatteryPilotTypography(isBengali),
            shapes = BatteryPilotShapes,
            content = content
        )
    }
}
