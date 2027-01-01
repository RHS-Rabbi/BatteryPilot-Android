package com.batterypilot.app.presentation.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.batterypilot.app.R

val InterFontFamily = FontFamily(
    Font(resId = R.font.inter_regular, weight = FontWeight.Normal),
    Font(resId = R.font.inter_semibold, weight = FontWeight.SemiBold),
    Font(resId = R.font.inter_bold, weight = FontWeight.Bold)
)

val NotoSansBengaliFontFamily = FontFamily(
    Font(resId = R.font.noto_sans_bengali_regular, weight = FontWeight.Normal),
    Font(resId = R.font.noto_sans_bengali_semibold, weight = FontWeight.SemiBold),
    Font(resId = R.font.noto_sans_bengali_bold, weight = FontWeight.Bold)
)

/**
 * Single Material 3 Typography definition supporting offline Inter (EN) & Noto Sans Bengali (BN).
 * Bengali gets extra line height so vowel signs (matra/kar) are never clipped at up to 200% font scale.
 * Live metric styles enable tabular numerals ("tnum") so digits never shift horizontally.
 */
fun buildBatteryPilotTypography(isBengali: Boolean): Typography {
    val family = if (isBengali) NotoSansBengaliFontFamily else InterFontFamily
    val bnExtra = if (isBengali) 4 else 0

    return Typography(
        // Ring value: 44 / 52 Bold (tabular figures)
        displaySmall = TextStyle(
            fontFamily = family,
            fontSize = 44.sp,
            lineHeight = (52 + bnExtra).sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.5).sp,
            fontFeatureSettings = "tnum"
        ),
        // Screen title: 24 / 32 Bold
        headlineSmall = TextStyle(
            fontFamily = family,
            fontSize = 24.sp,
            lineHeight = (32 + bnExtra).sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.25).sp
        ),
        // Tile value: 20 / 28 Bold (tabular figures)
        titleLarge = TextStyle(
            fontFamily = family,
            fontSize = 20.sp,
            lineHeight = (28 + bnExtra).sp,
            fontWeight = FontWeight.Bold,
            fontFeatureSettings = "tnum"
        ),
        // Card / section header: 16 / 24 SemiBold
        titleMedium = TextStyle(
            fontFamily = family,
            fontSize = 16.sp,
            lineHeight = (24 + bnExtra).sp,
            fontWeight = FontWeight.SemiBold
        ),
        // Button: 15 / 20 Bold
        labelLarge = TextStyle(
            fontFamily = family,
            fontSize = 15.sp,
            lineHeight = (20 + bnExtra).sp,
            fontWeight = FontWeight.Bold
        ),
        // Row text: 14 / 20 Regular
        bodyMedium = TextStyle(
            fontFamily = family,
            fontSize = 14.sp,
            lineHeight = (20 + bnExtra).sp,
            fontWeight = FontWeight.Normal,
            fontFeatureSettings = "tnum"
        ),
        // Body message: 14 / 22 Regular
        bodyLarge = TextStyle(
            fontFamily = family,
            fontSize = 14.sp,
            lineHeight = (22 + bnExtra).sp,
            fontWeight = FontWeight.Normal
        ),
        // Label, subtitle: 12 / 16 Regular
        bodySmall = TextStyle(
            fontFamily = family,
            fontSize = 12.sp,
            lineHeight = (16 + bnExtra).sp,
            fontWeight = FontWeight.Normal
        ),
        labelMedium = TextStyle(
            fontFamily = family,
            fontSize = 12.sp,
            lineHeight = (16 + bnExtra).sp,
            fontWeight = FontWeight.Normal
        ),
        // Bottom nav: 11 / 16 SemiBold
        labelSmall = TextStyle(
            fontFamily = family,
            fontSize = 11.sp,
            lineHeight = (16 + bnExtra).sp,
            fontWeight = FontWeight.SemiBold
        )
    )
}
