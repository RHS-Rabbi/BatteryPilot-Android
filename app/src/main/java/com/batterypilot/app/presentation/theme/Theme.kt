package com.batterypilot.app.presentation.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

// BatteryPilot Dark Palette (AMOLED friendly)
val BpDarkBg = Color(0xFF0B0F0E)
val BpDarkCard = Color(0xFF161D1B)
val BpDarkTrack = Color(0xFF24302C)
val BpDarkAccent = Color(0xFF4ADE9A)
val BpDarkWarning = Color(0xFFFFB454)
val BpDarkTextPrimary = Color(0xFFE8F1EE)
val BpDarkTextSecondary = Color(0xFF9DB0AA)
val BpDarkNavPill = Color(0xFF1F3A2E)

// BatteryPilot Matching Light Palette (WCAG AA contrast)
val BpLightBg = Color(0xFFF3F7F5)
val BpLightCard = Color(0xFFFFFFFF)
val BpLightTrack = Color(0xFFD9E5E0)
val BpLightAccent = Color(0xFF0E7A50)
val BpLightWarning = Color(0xFFB45309)
val BpLightTextPrimary = Color(0xFF10201B)
val BpLightTextSecondary = Color(0xFF4D635B)
val BpLightNavPill = Color(0xFFD9F2E6)

val BpError = Color(0xFFF87171)
val BpErrorLight = Color(0xFFDC2626)

@Immutable
data class BatteryPilotExtendedColors(
    val ringTrack: Color,
    val accentGreen: Color,
    val warningOrange: Color,
    val navSelectedPill: Color,
    val cardBorder: Color
)

val LocalBpColors = staticCompositionLocalOf {
    BatteryPilotExtendedColors(
        ringTrack = BpDarkTrack,
        accentGreen = BpDarkAccent,
        warningOrange = BpDarkWarning,
        navSelectedPill = BpDarkNavPill,
        cardBorder = BpDarkTrack
    )
}

private val DarkColorScheme = darkColorScheme(
    primary = BpDarkAccent,
    onPrimary = Color(0xFF042218),
    primaryContainer = BpDarkNavPill,
    onPrimaryContainer = BpDarkAccent,
    secondary = BpDarkWarning,
    onSecondary = Color(0xFF2B1800),
    background = BpDarkBg,
    onBackground = BpDarkTextPrimary,
    surface = BpDarkCard,
    onSurface = BpDarkTextPrimary,
    surfaceVariant = BpDarkTrack,
    onSurfaceVariant = BpDarkTextSecondary,
    outline = Color(0xFF24302C),
    error = BpError
)

private val AmoledColorScheme = DarkColorScheme.copy(
    background = Color(0xFF000000),
    surface = Color(0xFF0C1110),
    outline = Color(0xFF1E2925)
)

private val LightColorScheme = lightColorScheme(
    primary = BpLightAccent,
    onPrimary = Color.White,
    primaryContainer = BpLightNavPill,
    onPrimaryContainer = Color(0xFF084A30),
    secondary = BpLightWarning,
    onSecondary = Color.White,
    background = BpLightBg,
    onBackground = BpLightTextPrimary,
    surface = BpLightCard,
    onSurface = BpLightTextPrimary,
    surfaceVariant = BpLightTrack,
    onSurfaceVariant = BpLightTextSecondary,
    outline = Color(0xFFDCE7E2),
    error = BpErrorLight
)

// To bundle offline Inter & Noto Sans Bengali TTFs without internet permissions, place
// inter_regular.ttf / inter_bold.ttf and noto_sans_bengali_*.ttf into res/font/ and wire FontFamily(Font(...)).
val BatteryPilotFontFamily: FontFamily = FontFamily.SansSerif

private val BatteryPilotTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = BatteryPilotFontFamily,
        fontSize = 36.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.5).sp,
        fontFeatureSettings = "tnum"
    ),
    headlineSmall = TextStyle(
        fontFamily = BatteryPilotFontFamily,
        fontSize = 24.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.25).sp
    ),
    titleLarge = TextStyle(
        fontFamily = BatteryPilotFontFamily,
        fontSize = 20.sp,
        fontWeight = FontWeight.Bold,
        fontFeatureSettings = "tnum"
    ),
    titleMedium = TextStyle(
        fontFamily = BatteryPilotFontFamily,
        fontSize = 16.sp,
        fontWeight = FontWeight.SemiBold
    ),
    bodyMedium = TextStyle(
        fontFamily = BatteryPilotFontFamily,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    bodySmall = TextStyle(
        fontFamily = BatteryPilotFontFamily,
        fontSize = 12.sp,
        lineHeight = 16.sp
    ),
    labelMedium = TextStyle(
        fontFamily = BatteryPilotFontFamily,
        fontSize = 12.sp,
        fontWeight = FontWeight.Medium
    )
)

@Composable
fun BatteryPilotTheme(
    darkTheme: Boolean = true,
    amoledBlack: Boolean = false,
    content: @Composable () -> Unit
) {
    val scheme = when {
        amoledBlack -> AmoledColorScheme
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }
    val extended = if (darkTheme || amoledBlack) {
        BatteryPilotExtendedColors(
            ringTrack = BpDarkTrack,
            accentGreen = BpDarkAccent,
            warningOrange = BpDarkWarning,
            navSelectedPill = BpDarkNavPill,
            cardBorder = if (amoledBlack) Color(0xFF1E2925) else Color(0xFF222D2A)
        )
    } else {
        BatteryPilotExtendedColors(
            ringTrack = BpLightTrack,
            accentGreen = BpLightAccent,
            warningOrange = BpLightWarning,
            navSelectedPill = BpLightNavPill,
            cardBorder = Color(0xFFDCE7E2)
        )
    }

    CompositionLocalProvider(LocalBpColors provides extended) {
        MaterialTheme(
            colorScheme = scheme,
            typography = BatteryPilotTypography,
            content = content
        )
    }
}
