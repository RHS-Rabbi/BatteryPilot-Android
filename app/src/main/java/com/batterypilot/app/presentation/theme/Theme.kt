package com.batterypilot.app.presentation.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val TealPrimary = Color(0xFF0F766E)
val TealLight = Color(0xFF5EEAD4)
val SlateSurfaceLight = Color(0xFFF8FAFC)
val SlateCardLight = Color(0xFFFFFFFF)
val SlateBorderLight = Color(0xFFE2E8F0)
val SlateTextLight = Color(0xFF0F172A)
val SlateMutedLight = Color(0xFF475569)

val SlateSurfaceDark = Color(0xFF0B1120)
val SlateCardDark = Color(0xFF111827)
val SlateBorderDark = Color(0xFF1E293B)
val SlateTextDark = Color(0xFFF1F5F9)
val SlateMutedDark = Color(0xFF94A3B8)

val AmoledSurface = Color(0xFF000000)
val AmoledCard = Color(0xFF0A0A0A)
val AmoledBorder = Color(0xFF1F2937)

val StatusAmber = Color(0xFFD97706)
val StatusCrimson = Color(0xFFDC2626)

private val LightColorScheme = lightColorScheme(
    primary = TealPrimary,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFCCFBF1),
    onPrimaryContainer = Color(0xFF115E59),
    background = SlateSurfaceLight,
    onBackground = SlateTextLight,
    surface = SlateCardLight,
    onSurface = SlateTextLight,
    surfaceVariant = Color(0xFFF1F5F9),
    onSurfaceVariant = SlateMutedLight,
    outline = SlateBorderLight,
    error = StatusCrimson
)

private val DarkColorScheme = darkColorScheme(
    primary = TealLight,
    onPrimary = Color(0xFF042F2E),
    primaryContainer = Color(0xFF134E4A),
    onPrimaryContainer = Color(0xFFCCFBF1),
    background = SlateSurfaceDark,
    onBackground = SlateTextDark,
    surface = SlateCardDark,
    onSurface = SlateTextDark,
    surfaceVariant = Color(0xFF1E293B),
    onSurfaceVariant = SlateMutedDark,
    outline = SlateBorderDark,
    error = Color(0xFFF87171)
)

private val AmoledColorScheme = darkColorScheme(
    primary = TealLight,
    onPrimary = Color(0xFF042F2E),
    primaryContainer = Color(0xFF0D3B38),
    onPrimaryContainer = Color(0xFFCCFBF1),
    background = AmoledSurface,
    onBackground = Color(0xFFF8FAFC),
    surface = AmoledCard,
    onSurface = Color(0xFFF8FAFC),
    surfaceVariant = Color(0xFF111827),
    onSurfaceVariant = SlateMutedDark,
    outline = AmoledBorder,
    error = Color(0xFFF87171)
)

private val BatteryPilotTypography = Typography(
    displaySmall = TextStyle(fontSize = 36.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp),
    headlineSmall = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.SemiBold),
    titleMedium = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontSize = 12.sp, lineHeight = 17.sp),
    labelMedium = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium)
)

@Composable
fun BatteryPilotTheme(
    darkTheme: Boolean,
    amoledBlack: Boolean = false,
    content: @Composable () -> Unit
) {
    val scheme = when {
        amoledBlack -> AmoledColorScheme
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }
    MaterialTheme(
        colorScheme = scheme,
        typography = BatteryPilotTypography,
        content = content
    )
}
